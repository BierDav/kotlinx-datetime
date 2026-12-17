# DotKt notes (workstream small-libs, kotlinx-datetime)

DotKt.Sdk.Mpp 0.9.37, net10.0, GitHub Actions ubuntu-latest.

- **One common + one platform module only.** An intermediate source set (`commonKotlin`) that both actualizes
  `common` and declares its own `expect`s cannot be compiled as is: its `expect`s would sit in the platform module
  next to their `actual`s. The port excludes `commonKotlin/src/internal/Platform.kt` (three `expect fun`s) and
  declares the functions plainly in `clrMain`.
- `kotlin.time.Instant` / `Clock` come from the DotKt stdlib (`Clock.System` → `DateTimeOffset.UtcNow`).
- Time zones: `System.TimeZoneInfo` (see `clr/README.md` for Tizen / InvariantGlobalization).
- **`@Suppress("INVISIBLE_MEMBER")` does not reach across assemblies**: `DateTimeUnitSerializers.kt` extends
  kotlinx.serialization's `AbstractPolymorphicSerializer`, whose constructor is internal; kotc fails with
  `unresolved reference '<init>'`. `clr/src/DateTime/commonClr` holds a copy where the two polymorphic serializers
  implement `KSerializer` by delegating to `SealedClassSerializer` (same wire format; the public supertype differs).
- **Local inline functions are not supported** (`Tzfile.kt(94,5): local inline functions are not yet supported`).
  `Tzfile.kt` is unused on the CLR (no TZif parsing), so it is excluded.
