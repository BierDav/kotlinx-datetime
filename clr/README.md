# kotlinx-datetime on the CLR (DotKt)

kotlinx-datetime **0.8.0** `core` compiled to .NET IL with [DotKt](https://github.com/tmyt/dotkt)
(`DotKt.Sdk.Mpp` 0.9.37), following the `tmyt/dotktx.compose` porting pattern.

| Directory | Upstream module | Assembly / package |
|---|---|---|
| `src/DateTime` | `core` (`kotlinx-datetime`) | `DotKtX.Kotlinx.DateTime` |

## Source sets

- `core/common` — the common set (`-Xcommon-sources`), compiled unchanged.
- `core/commonKotlin` — the pure-Kotlin implementation shared by Native and Wasm/WASI (`LocalDate`, `LocalDateTime`,
  `LocalTime`, `UtcOffset`, `TimeZone`, `RegionTimeZone`, the format machinery), compiled unchanged as part of the
  CLR fragment, except `commonKotlin/src/internal/Platform.kt`, which only declares three `expect` functions.
  DotKt compiles exactly one common and one platform module, so an intermediate source set's own `expect`s
  cannot be actualized; `clrMain` declares those functions as ordinary functions instead.
- `clrMain/.../TimeZoneClr.kt` — time zone rules from `System.TimeZoneInfo` (`TimeZoneInfoRules : TimeZoneRules`
  plugged into the upstream `RegionTimeZone`). Gaps and overlaps are found by probing `GetUtcOffset` a day either
  side and bisecting to the transition second, so only `TimeZoneInfo.GetUtcOffset(DateTimeOffset)` is relied on.
- `kotlin.time.Instant` / `kotlin.time.Clock` (which kotlinx-datetime 0.7+ uses) come from the DotKt stdlib,
  whose `Clock.System` reads `System.DateTimeOffset.UtcNow`.
- kotlinx.serialization: `common` references the serializers, so the project references the CLR port in
  `BierDav/kotlinx.serialization` (branch `clr/dotkt`, `clr/src/Core`). CI clones it to
  `clr/artifacts/kotlinx.serialization`; set `-p:KotlinxSerializationClrDir=...` for another checkout. The
  serialization compiler plugin is not applied: the classes use explicit `@Serializable(with = ...)` serializers.

## Time zone database and Tizen

On Linux (and Tizen) .NET reads the IANA tz database from `/usr/share/zoneinfo` (or `$TZDIR`), so zone ids are IANA
ids and no ICU is needed: with `InvariantGlobalization` (typical on Tizen to avoid shipping ICU) only localized display
names and the Windows↔IANA id conversion are lost. CI runs the smoke test a second time with
`DOTNET_SYSTEM_GLOBALIZATION_INVARIANT=1 TZ=Europe/Vienna`. If a device has no `/usr/share/zoneinfo`, only `UTC` and
fixed offsets work; shipping tzdata in the app and pointing `TZDIR` at it is the fallback. On Windows `TimeZoneInfo`
resolves IANA ids through ICU, which InvariantGlobalization disables.

## Build and verify

```sh
git clone --depth 1 -b clr/dotkt https://github.com/BierDav/kotlinx.serialization.git clr/artifacts/kotlinx.serialization
cd clr && dotnet run --project tests/datetime-smoke/datetime-smoke.ktproj -c Release
```
