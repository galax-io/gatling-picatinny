# Reference

Technical reference for Gatling Picatinny's public packages, classes, configuration keys, feeder catalogs, and deprecations. All signatures and behaviors are verified against `v1.31.0` / `main`.

- [Configuration, Secret Masking, and Diagnostics](configuration-and-diagnostics.md) — `SimulationConfig`, `IntensityConverter`, secret masking, `Utility`, `StartupBanner`, and `Diagnostics`
- [Feeders](feeders.md) — `GeneratedFeeder`, feeder combinators, `SequentialFeeder`, `CustomFeeder`, `CurrentDateFeeder`, `SeparatedValuesFeeder`, `VaultFeeder`, `EnvFeeder`, and `HttpJsonFeeder`
- [Faker API](faker-api.md) — `Generator[A]`, `Faker.*`, `FakerData`, `FakerApi` (Java/Kotlin), and thread-safety matrix
- [JWT](jwt.md) — `jwt`, `JwtGeneratorBuilder`, `ClaimsBuilder`, `JwtKeys` / `JwtKeysJ`, session helpers, and measured token generation timings
- [Redis and SessionStorage](redis-and-storage.md) — Redis scenario commands, `GenericRedisActionBuilder`, `SessionStorage`, backends, and `CookieParser`
- [Templates and Profiles](templates-and-profiles.md) — JSON/XML body DSL, `Templates` file loader, `ProfileBuilderNew` (v2 YAML), and `ProfileBuilder` (v1)
- [Transactions and Assertions](transactions-and-assertions.md) — `SimulationWithTransactions`, `OpenNfrAssertions` (`v0.8.0`), and legacy NFR-YAML assertions
- [Deprecations](deprecations.md) — Complete registry of deprecated APIs and their replacements
