# Configuration & Diagnostics Reference

Complete reference for `SimulationConfig`, `IntensityConverter`, `Utility` diagnostics, and secret masking.

## `SimulationConfig`

- **Scala object:** `org.galaxio.gatling.config.SimulationConfig`
- **Java/Kotlin facade:** `org.galaxio.gatling.javaapi.SimulationConfig`
- **Exception:** `org.galaxio.gatling.config.SimulationConfigException`
- **Resolution order:** `ConfigFactory.systemProperties().withFallback(ConfigFactory.load("simulation.conf"))` (JVM `-D` system properties override `simulation.conf`).

### Built-in simulation properties

| Property | Scala type | Java/Kotlin return type | Default | Validation on first read |
|---|---|---|---|---|
| `baseUrl` | `String` | `String` | Required | Must be present and a string |
| `baseAuthUrl` | `String` | `String` | Required | Must be present and a string |
| `wsBaseUrl` | `String` | `String` | Required | Must be present and a string |
| `stagesNumber` | `Int` | `Integer` | `1` | Must be `> 0` |
| `rampDuration` | `FiniteDuration` | `java.time.Duration` | Required | Must be `>= 0` |
| `stageDuration` | `FiniteDuration` | `java.time.Duration` | Required | Must be `> 0` |
| `testDuration` | `FiniteDuration` | `java.time.Duration` | `(rampDuration + stageDuration) * stagesNumber` | Must be `> 0` |
| `intensity` | `Double` (rps) | `Double` (rps) | Required | Parsed via `IntensityConverter.getIntensityFromString`; must be `> 0` rps |

### Custom parameter getters

Required getters throw `SimulationConfigException` if the path is missing or has an incompatible type. Optional getters return `None` (Scala) or `Optional.empty()` (Java/Kotlin). Java/Kotlin callers pass a non-null `path` (`NullPointerException` on `null`).

| Parameter type | Required (`SimulationConfig.*`) | Optional | With default *(Scala only)* |
|---|---|---|---|
| String | `getStringParam(path)` | `getOptStringParam(path)` | `getStringParam(path, default)` |
| Int | `getIntParam(path)` | `getOptIntParam(path)` | `getIntParam(path, default)` |
| Double | `getDoubleParam(path)` | `getOptDoubleParam(path)` | `getDoubleParam(path, default)` |
| Duration | `getDurationParam(path)` (`FiniteDuration` / `java.time.Duration`) | `getOptDurationParam(path)` | `getDurationParam(path, default)` |
| Boolean | `getBooleanParam(path)` | `getOptBooleanParam(path)` | `getBooleanParam(path, default)` |
| List of strings | `getStringListParam(path)` (`List[String]` / `java.util.List[String]`) | `getOptStringListParam(path)` | `getStringListParam(path, default)` |
| Nested HOCON block | `getConfigParam(path)` (`com.typesafe.config.Config`) | `getOptConfigParam(path)` | `getConfigParam(path, default)` |

> **Internal `BigDecimal` support:** `SimulationConfigUtils` also supports `TypeTag[BigDecimal]` via `simulationConfig.get[BigDecimal](path)`, though `SimulationConfig` does not expose a dedicated public `getBigDecimalParam` helper.

---

## `IntensityConverter`

- **Scala object:** `org.galaxio.gatling.utils.IntensityConverter`
- **Java/Kotlin facade:** `org.galaxio.gatling.javaapi.utils.IntensityConverter`

### String parsing (`getIntensityFromString`)

Accepts `<number>[ unit]` (matched by `^(\d+(?:\.\d+)?)\s*([a-zA-Z]+)?$`):

| Unit (case-insensitive) | Conversion to requests/sec |
|---|---|
| `rps` or omitted | `value` |
| `rpm` | `value / 60` |
| `rph` | `value / 3600` |

Rejects `null`, empty strings, leading/trailing dots (`".5"`, `"1."`), negative numbers, non-finite values, and unsupported units with `IllegalArgumentException`.

### Numeric unit helpers

- **Scala implicit class `IntensityConverter.toRps`:** `60.0.rpm` → `1.0`, `3600.0.rph` → `1.0`, `10.0.rps` → `10.0`.
- **Java/Kotlin static methods:** `IntensityConverter.rph(double)`, `IntensityConverter.rpm(double)`, `IntensityConverter.rps(double)`.

---

## Startup Banner & Diagnostics (`Utility`)

- **Scala object:** `org.galaxio.gatling.utils.Utility`
- **Java/Kotlin facade:** `org.galaxio.gatling.javaapi.Utility`
- **SLF4J logger category:** `org.galaxio.gatling.diagnostics` (emitted at `INFO` level as one log event per block)

### Configuration keys

| Key | Default | Effect |
|---|---|---|
| `picatinny.startup.banner.enabled` | `true` | Controls `Utility.banner(...)` emission |
| `picatinny.diagnostics.enabled` | `false` | Controls `Utility.diagnostics()` emission |

### Methods

| Method | Language | Behavior |
|---|---|---|
| `Utility.banner()` | Scala, Java, Kotlin | Reads `baseUrl`, `intensity`, `stagesNumber`, `rampDuration`, `stageDuration`, `testDuration` from `simulation.conf`; reports `unavailable : missing ...` if required keys are missing |
| `Utility.banner(step)` | Scala | Parses one `OpenInjectionStep` or `ClosedInjectionStep` |
| `Utility.banner(steps: Iterable[_])` | Scala | Parses a collection of `OpenInjectionStep` or `ClosedInjectionStep` |
| `Utility.banner(steps: Product)` | Scala | Parses a tuple of `OpenInjectionStep` or `ClosedInjectionStep` |
| `Utility.banner(OpenInjectionStep...)` | Java, Kotlin | Parses Java/Kotlin open injection steps |
| `Utility.banner(ClosedInjectionStep...)` | Java, Kotlin | Parses Java/Kotlin closed injection steps |
| `Utility.diagnostics()` | Scala, Java, Kotlin | Logs Java version/vendor, OS/arch, default `ZoneId`, `user.dir`, heap memory (`max`/`total`/`free`), and redacted JVM input arguments |

---

## Secret Redaction

Applied automatically to:
1. Every `SimulationConfig` parameter read (including nested `Config` blocks logged leaf-by-leaf).
2. `StartupBanner` `Base URL` (`user:password@` userinfo stripped to `******@`).
3. `Diagnostics` JVM `-Dkey=value` / `-Dkey:value` input arguments.
4. `SigningKey.StringSecret.toString` (`StringSecret(******)`) and `SigningKey.AsymmetricKey.toString` (`AsymmetricKey(******)`).

### Configuration keys

| Key | Default | Description |
|---|---|---|
| `picatinny.redaction.additionalSensitiveKeys` | `[]` | Additional terms normalized across camelCase / snake_case / kebab-case and merged into the compound-term set |
| `picatinny.redaction.replacement` | `"******"` | Placeholder string rendered for sensitive config values and `-D` JVM arguments |

### Built-in redaction rules

Sensitivity is evaluated on the **last path segment** (split on `.` and `/`), split into lowercase words across camelCase, `_`, `-`, and spaces using `Locale.ROOT`:

- **Strong standalone words:** `password`, `passwd`, `pwd`, `secret`, `token`, `credential`, `credentials`, `passphrase`, `authorization`, `bearer` (suppressed when immediately followed by a benign structural tail).
- **Benign structural tails:** `bucket`, `size`, `count`, `limit`, `length`, `timeout`, `ttl`, `interval`, `expiry`, `rotation`, `age` (so `tokenBucketSize`, `passwordLength`, `secretRotation` stay visible).
- **Built-in compound terms (suffix-anchored):** `apikey`, `privatekey`, `clientsecret`, `accesskey`, `secretkey` (plus any user terms from `picatinny.redaction.additionalSensitiveKeys`).
- **Suffix floor:** separator-less single-word keys ending in any strong or compound term (for example `dbpassword`, `apisecret`, `accesstoken`) are also masked.
