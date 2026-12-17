import kotlinx.datetime.*
import kotlinx.datetime.format.*
import kotlin.time.Clock
import kotlin.time.Instant

private var failures = 0

private fun <T> expect(name: String, expected: T, actual: () -> T) {
    val result = try { actual() } catch (e: Throwable) { "threw $e" }
    val ok = result == expected
    println((if (ok) "ok   " else "FAIL ") + name + " -> " + result + (if (ok) "" else " (expected $expected)"))
    if (!ok) failures++
}

fun main() {
    // Pure-Kotlin calendar arithmetic and ISO formats (commonKotlin).
    val date = LocalDate(2026, 12, 17)
    expect("LocalDate.toString", "2026-12-17") { date.toString() }
    expect("plus 2 months", LocalDate(2027, 2, 17)) { date.plus(DatePeriod(months = 2)) }
    expect("dayOfWeek", DayOfWeek.THURSDAY) { date.dayOfWeek }
    expect("parse ISO", LocalDateTime(2026, 12, 17, 14, 30, 5)) { LocalDateTime.parse("2026-12-17T14:30:05") }
    expect("daysUntil", 14) { date.daysUntil(LocalDate(2026, 12, 31)) }
    expect("periodUntil", DatePeriod(years = 1, months = 1, days = 1)) { date.periodUntil(LocalDate(2028, 1, 18)) }

    // Custom formats (the format DSL Quay uses for dates and times).
    val german = LocalDate.Format { day(); char('.'); monthNumber(); char('.'); year() }
    expect("format dd.MM.yyyy", "17.12.2026") { date.format(german) }
    expect("parse dd.MM.yyyy", date) { german.parse("17.12.2026") }
    val time = LocalTime.Format { hour(); char(':'); minute() }
    expect("format HH:mm", "09:05") { LocalTime(9, 5).format(time) }
    val names = LocalDate.Format { dayOfWeek(DayOfWeekNames.ENGLISH_ABBREVIATED); chars(", "); monthName(MonthNames.ENGLISH_FULL); char(' '); day(Padding.NONE) }
    expect("format names", "Thu, December 17") { date.format(names) }
    expect("RFC 1123", "Thu, 17 Dec 2026 13:30:00 GMT") {
        DateTimeComponents.Formats.RFC_1123.format { setDateTimeOffset(LocalDateTime(2026, 12, 17, 13, 30), UtcOffset.ZERO) }
    }

    // Time zones through System.TimeZoneInfo.
    expect("UTC", "UTC") { TimeZone.UTC.id }
    expect("fixed +02:00", UtcOffset(hours = 2)) { TimeZone.of("+02:00").offsetAt(Instant.parse("2026-01-01T00:00:00Z")) }
    val vienna = TimeZone.of("Europe/Vienna")
    expect("Vienna winter offset", UtcOffset(hours = 1)) { vienna.offsetAt(Instant.parse("2026-01-15T12:00:00Z")) }
    expect("Vienna summer offset", UtcOffset(hours = 2)) { vienna.offsetAt(Instant.parse("2026-07-15T12:00:00Z")) }
    expect("instant -> Vienna", LocalDateTime(2026, 7, 1, 14, 0)) { Instant.parse("2026-07-01T12:00:00Z").toLocalDateTime(vienna) }
    expect("Vienna -> instant", Instant.parse("2026-12-17T13:00:00Z")) { LocalDateTime(2026, 12, 17, 14, 0).toInstant(vienna) }
    expect("gap 02:30 moves forward", Instant.parse("2026-03-29T01:30:00Z")) { LocalDateTime(2026, 3, 29, 2, 30).toInstant(vienna) }
    expect("overlap 02:30 takes earlier offset", Instant.parse("2026-10-25T00:30:00Z")) { LocalDateTime(2026, 10, 25, 2, 30).toInstant(vienna) }
    expect("atStartOfDay", Instant.parse("2026-12-16T23:00:00Z")) { date.atStartOfDayIn(vienna) }
    val ny = TimeZone.of("America/New_York")
    expect("New York 1999 offset", UtcOffset(hours = -5)) { ny.offsetAt(Instant.parse("1999-12-31T12:00:00Z")) }
    expect("Kolkata +05:30", UtcOffset(hours = 5, minutes = 30)) { TimeZone.of("Asia/Kolkata").offsetAt(Instant.parse("2026-01-01T00:00:00Z")) }
    expect("plus 1 day across DST", Instant.parse("2026-03-29T22:00:00Z")) {
        Instant.parse("2026-03-28T23:00:00Z").plus(1, DateTimeUnit.DAY, vienna)
    }
    expect("unknown zone throws", true) {
        try { TimeZone.of("Mars/Olympus"); false } catch (e: IllegalTimeZoneException) { true }
    }
    expect("availableZoneIds has Europe/Vienna", true) { "Europe/Vienna" in TimeZone.availableZoneIds }

    // Instant and Clock come from the DotKt stdlib (kotlin.time, System.DateTimeOffset).
    val now = Clock.System.now()
    expect("Clock.System.now after 2026-01-01", true) { now > Instant.parse("2026-01-01T00:00:00Z") }
    val zone = TimeZone.currentSystemDefault()
    println("info system zone=${zone.id} now=${now.toLocalDateTime(zone)}")

    if (failures == 0) println("SMOKE PASSED") else { println("SMOKE FAILED ($failures)"); throw IllegalStateException("smoke failed") }
}
