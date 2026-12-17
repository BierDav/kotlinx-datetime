/*
 * CLR time zones for kotlinx-datetime: zone rules come from System.TimeZoneInfo.
 *
 * On Linux (and Tizen) .NET reads the IANA tz database from /usr/share/zoneinfo (or $TZDIR), so ids are IANA ids
 * ("Europe/Vienna") and this needs no ICU: InvariantGlobalization only loses localized display names and the
 * Windows <-> IANA id conversion. On Windows, TimeZoneInfo uses Windows ids; IANA ids still resolve there through
 * ICU (.NET 6+), which InvariantGlobalization disables.
 */
package kotlinx.datetime.internal

import kotlinx.datetime.*
import kotlin.time.Instant
import System.DateTimeOffset
import System.TimeZoneInfo

internal fun timeZoneById(zoneId: String): TimeZone =
    RegionTimeZone(TimeZoneInfoRules(TimeZoneInfo.FindSystemTimeZoneById(zoneId)), zoneId)

internal fun getAvailableZoneIds(): Set<String> {
    val result = HashSet<String>()
    for (zone in TimeZoneInfo.GetSystemTimeZones()) result.add(zone.Id)
    return result
}

internal fun currentSystemDefaultZone(): Pair<String, TimeZone?> {
    val local = TimeZoneInfo.Local
    var id: String = local.Id
    // .NET names a zone it could not map to an id (e.g. /etc/localtime copied instead of symlinked) "Local".
    if (id == "Local" || id.isEmpty()) return "Local" to RegionTimeZone(TimeZoneInfoRules(local), "Local")
    if (!id.contains('/') && id != "UTC") {
        // A Windows id: prefer the IANA id when ICU is available.
        val iana = windowsIdToIana(id)
        if (iana != null) id = iana
    }
    return id to RegionTimeZone(TimeZoneInfoRules(local), id)
}

private fun windowsIdToIana(windowsId: String): String? = try {
    val converted = TimeZoneInfo.FindSystemTimeZoneById(windowsId).Id
    if (converted.contains('/')) converted else null
} catch (e: Throwable) {
    null
}

// DateTimeOffset covers 0001-01-01T00:00:00Z .. 9999-12-31T23:59:59Z; outside it, the nearest offset is used.
private const val MIN_EPOCH_SECONDS = -62135596800L
private const val MAX_EPOCH_SECONDS = 253402300799L
private const val TICKS_PER_SECOND = 10_000_000L
private const val SECONDS_PER_DAY_L = 86_400L

internal class TimeZoneInfoRules(private val zone: TimeZoneInfo) : TimeZoneRules {

    private fun offsetAtEpochSecond(epochSecond: Long): UtcOffset {
        val clamped = epochSecond.coerceIn(MIN_EPOCH_SECONDS, MAX_EPOCH_SECONDS)
        val offset = zone.GetUtcOffset(DateTimeOffset.FromUnixTimeSeconds(clamped))
        return UtcOffset(seconds = (offset.Ticks / TICKS_PER_SECOND).toInt())
    }

    override fun infoAtInstant(instant: Instant): UtcOffset = offsetAtEpochSecond(instant.epochSeconds)

    override fun infoAtDatetime(localDateTime: LocalDateTime): OffsetInfo {
        // Seconds of the local date-time read as if it were UTC; real instants are within a day of it.
        val localAsUtc = localDateTime.toEpochSecond(UtcOffset.ZERO)
        val before = offsetAtEpochSecond(localAsUtc - SECONDS_PER_DAY_L)
        val after = offsetAtEpochSecond(localAsUtc + SECONDS_PER_DAY_L)
        if (before == after) return OffsetInfo.Regular(before)
        val beforeValid = offsetAtEpochSecond(localAsUtc - before.totalSeconds) == before
        val afterValid = offsetAtEpochSecond(localAsUtc - after.totalSeconds) == after
        if (beforeValid != afterValid) return OffsetInfo.Regular(if (beforeValid) before else after)
        // Both valid (overlap) or neither (gap): find the transition instant between the two offsets.
        var lo = localAsUtc - SECONDS_PER_DAY_L  // offset == before
        var hi = localAsUtc + SECONDS_PER_DAY_L  // offset != before
        while (hi - lo > 1) {
            val mid = lo + (hi - lo) / 2
            if (offsetAtEpochSecond(mid) == before) lo = mid else hi = mid
        }
        return OffsetInfo(Instant.fromEpochSeconds(hi), before, after)
    }
}
