# Configuration, Secret Masking, and Diagnostics Reference

This reference documents `SimulationConfig`, `IntensityConverter`, secret masking, `Utility`, `StartupBanner`, and `Diagnostics`.

## Packages and Entry Points

| Language | Configuration | Intensity | Diagnostics / Banner |
|---|---|---|---|
| Scala | `org.galaxio.gatling.config.SimulationConfig._` | `org.galaxio.gatling.utils.IntensityConverter._` | `org.galaxio.gatling.utils.Utility` |
| Java / Kotlin | `org.galaxio.gatling.javaapi.SimulationConfig` | `org.galaxio.gatling.javaapi.utils.IntensityConverter` | `org.galaxio.gatling.javaapi.Utility` |

Exceptions: `org.galaxio.gatling.config.SimulationConfigException` (extends `RuntimeException`).

## Configuration Loading and Precedence

`SimulationConfig` loads `simulation.conf` from the classpath with JVM system properties taking precedence:

```text
ConfigFactory.systemProperties().withFallback(ConfigFactory.load("simulation.conf"))
```

Every `SimulationConfig` read logs the resolved value at `INFO` level after masking sensitive keys.

## `SimulationConfig` Built-in Parameters

| Property | Scala type | Java / Kotlin return type | Default | Validation rule |
|---|---|---|---|---|
| `baseUrl` | `String` | `String` | Required | — |
| `baseAuthUrl` | `String` | `String` | Required | — |
| `wsBaseUrl` | `String` | `String` | Required | — |
| `stagesNumber` | `Int` | `Integer` | `1` | Must be `> 0` |
| `rampDuration` | `FiniteDuration` | `java.time.Duration` | Required | Must be `>= 0` |
| `stageDuration` | `FiniteDuration` | `java.time.Duration` | Required | Must be `> 0` |
| `testDuration` | `FiniteDuration` | `java.time.Duration` | `(rampDuration + stageDuration) * stagesNumber` | Must be `> 0` |
| `intensity` | `Double` (rps) | `Double` (rps) | Required | Parsed via `IntensityConverter.getIntensityFromString`; must be `> 0` |

## `SimulationConfig` Methods

### Scala (`org.galaxio.gatling.config.SimulationConfig`)

| Method | Return type | Missing-key behavior |
|---|---|---|
| `getStringParam(path)` / `getStringParam(path, default)` | `String` | Throws `SimulationConfigException` / returns `default` |
| `getIntParam(path)` / `getIntParam(path, default)` | `Int` | Throws `SimulationConfigException` / returns `default` |
| `getDoubleParam(path)` / `getDoubleParam(path, default)` | `Double` | Throws `SimulationConfigException` / returns `default` |
| `getDurationParam(path)` / `getDurationParam(path, default)` | `FiniteDuration` | Throws `SimulationConfigException` / returns `default` |
| `getBooleanParam(path)` / `getBooleanParam(path, default)` | `Boolean` | Throws `SimulationConfigException` / returns `default` |
| `getStringListParam(path)` / `getStringListParam(path, default)` | `List[String]` | Throws `SimulationConfigException` / returns `default` |
| `getConfigParam(path)` / `getConfigParam(path, default)` | `Config` | Throws `SimulationConfigException` / returns `default` |
| `getOptStringParam(path)` | `Option[String]` | Returns `None` |
| `getOptIntParam(path)` | `Option[Int]` | Returns `None` |
| `getOptDoubleParam(path)` | `Option[Double]` | Returns `None` |
| `getOptDurationParam(path)` | `Option[FiniteDuration]` | Returns `None` |
| `getOptBooleanParam(path)` | `Option[Boolean]` | Returns `None` |
| `getOptStringListParam(path)` | `Option[List[String]]` | Returns `None` |
| `getOptConfigParam(path)` | `Option[Config]` | Returns `None` |

### Java and Kotlin (`org.galaxio.gatling.javaapi.SimulationConfig`)

Passing a `null` path throws `NullPointerException`. Default-value overloads are Scala-only; Java and Kotlin expose the required and `Optional` getters:

| Method | Return type | Missing-key behavior |
|---|---|---|
| `baseUrl()`, `baseAuthUrl()`, `wsBaseUrl()` | `String` | Throws `SimulationConfigException` |
| `stagesNumber()` | `Integer` | Defaults to `1` |
| `rampDuration()`, `stageDuration()`, `testDuration()` | `java.time.Duration` | Throws `SimulationConfigException` (`testDuration` defaults to `(rampDuration + stageDuration) * stagesNumber`) |
| `intensity()` | `Double` | Throws `SimulationConfigException` |
| `getStringParam(path)` | `String` | Throws `SimulationConfigException` |
| `getIntParam(path)` | `Integer` | Throws `SimulationConfigException` |
| `getDoubleParam(path)` | `Double` | Throws `SimulationConfigException` |
| `getDurationParam(path)` | `java.time.Duration` | Throws `SimulationConfigException` |
| `getBooleanParam(path)` | `Boolean` | Throws `SimulationConfigException` |
| `getStringListParam(path)` | `List<String>` | Throws `SimulationConfigException` |
| `getConfigParam(path)` | `com.typesafe.config.Config` | Throws `SimulationConfigException` |
| `getOptStringParam(path)` | `Optional<String>` | Returns `Optional.empty()` |
| `getOptIntParam(path)` | `Optional<Integer>` | Returns `Optional.empty()` |
| `getOptDoubleParam(path)` | `Optional<Double>` | Returns `Optional.empty()` |
| `getOptDurationParam(path)` | `Optional<java.time.Duration>` | Returns `Optional.empty()` |
| `getOptBooleanParam(path)` | `Optional<Boolean>` | Returns `Optional.empty()` |
| `getOptStringListParam(path)` | `Optional<List<String>>` | Returns `Optional.empty()` |
| `getOptConfigParam(path)` | `Optional<com.typesafe.config.Config>` | Returns `Optional.empty()` |

## `IntensityConverter`

`IntensityConverter` converts rate strings and numeric rates into requests per second (`Double`).

### String Grammar (`getIntensityFromString`)

- Regex: `^(\d+(?:\.\d+)?)\s*([a-zA-Z]+)?$` (after `trim`).
- Supported units (case-insensitive): `rps` (×1), `rpm` (÷60), `rph` (÷3600). Omitted unit defaults to `rps`.
- Rejected with `IllegalArgumentException`: `null`, malformed numbers (`.5`, `1.`, `1.2.3`), negative numbers, non-finite values, or unsupported units.

### Scala Implicit Conversions and Java Static Helpers

| Scala (`IntensityConverter.toRps`) | Java / Kotlin (`IntensityConverter.*`) | Conversion |
|---|---|---|
| `count.rps` | `IntensityConverter.rps(count)` | `count` |
| `count.rpm` | `IntensityConverter.rpm(count)` | `count / 60.0` |
| `count.rph` | `IntensityConverter.rph(count)` | `count / 3600.0` |
| `getIntensityFromString(s)` | `IntensityConverter.getIntensityFromString(s)` | Parses `<number>[ unit]` to rps |

## Secret Masking

Secret masking applies to `SimulationConfig` reads, nested `Config` blocks (printed leaf-by-leaf), `StartupBanner` `baseUrl` userinfo (`user:<password>@`), all `Diagnostics` JVM arguments (key-value redaction for `-Dkey=value` / `-Dkey:value` and URL userinfo redaction for any argument), and the `VaultFeeder` plaintext-HTTP warning.

### Configuration Keys

| Key | Type | Default | Behavior |
|---|---|---|---|
| `picatinny.redaction.additionalSensitiveKeys` | `List[String]` | `[]` | Merged into the built-in compound term set (cannot weaken built-in terms) |
| `picatinny.redaction.replacement` | `String` | `"******"` | Masking placeholder for sensitive config and JVM arg values |

### Matching Rules

Sensitivity is evaluated on the **last path segment** (split on `.` and `/`), split into lowercase (`Locale.ROOT`) words across camelCase, `_`, and `-` boundaries:

| Rule | Built-in terms | Notes |
|---|---|---|
| Strong standalone words | `password`, `passwd`, `pwd`, `secret`, `token`, `credential`, `credentials`, `passphrase`, `authorization`, `bearer` | Masked unless immediately followed by a benign structural tail |
| Benign structural tails | `bucket`, `size`, `count`, `limit`, `length`, `timeout`, `ttl`, `interval`, `expiry`, `rotation`, `age` | Prevents false positives such as `tokenBucketSize`, `passwordLength` |
| Compound terms | `apikey`, `privatekey`, `clientsecret`, `accesskey`, `secretkey` (+ user `additionalSensitiveKeys`) | Matched against contiguous suffix-anchored word runs |
| Suffix floor | Any joined segment ending with a strong or compound term | Catches separator-less keys such as `dbpassword` or `apisecret` while keeping `secretariat` or `apiKeyboard` visible |

URL credentials are masked by value, whatever the key is called: the userinfo of `scheme://user:<password>@host` (including passwords containing `@` or `"`, and URLs embedded inside query parameters) is replaced with `scheme://<replacement>@host` in `SimulationConfig` reads (nested blocks included) and in every `Diagnostics` JVM argument, using `picatinny.redaction.replacement` (default `******`). The startup banner masks `baseUrl` (including the `//user:<password>@host` form) and the `VaultFeeder` plaintext-HTTP warning masks `vaultUrl`, both always printing `******`. A quote closes a value when followed by `,`, `;`, `:`, `]`, `}`, or `)`. Credentials elsewhere in a URL, such as a `?password=` query parameter, are not detected by this rule.

## Startup Banner and Diagnostics (`Utility`)

### Configuration Keys

| Key | Type | Default | Controls |
|---|---|---|---|
| `picatinny.startup.banner.enabled` | `Boolean` | `true` | `Utility.banner(...)` emission |
| `picatinny.diagnostics.enabled` | `Boolean` | `false` | `Utility.diagnostics()` emission |
| `galaxio.transactions.maxInFlight` | `Int` | `100000` | In-flight transaction event cap (see [Transactions and Assertions Reference](transactions-and-assertions.md)) |

### Logging Contract

- Logger backend: SLF4J (`scala-logging`), no `logback.xml` is bundled by Picatinny.
- Logger category: `org.galaxio.gatling.diagnostics` at `INFO` level, emitted as a single multi-line log event per `banner` or `diagnostics` call.

### `Utility` Methods

| Language | Method | Behavior |
|---|---|---|
| Scala | `Utility.banner()` | Reads `baseUrl`, `intensity`, `stagesNumber`, `rampDuration`, `stageDuration`, `testDuration` from `simulation.conf` |
| Scala | `Utility.banner(step: OpenInjectionStep)` | Parses single open injection step |
| Scala | `Utility.banner(step: ClosedInjectionStep)` | Parses single closed injection step |
| Scala | `Utility.banner(steps: Iterable[_])` | Parses Scala open or closed injection steps |
| Scala | `Utility.banner(steps: Product)` | Parses tuple of Scala injection steps |
| Scala | `Utility.banner(steps: Array[io.gatling.javaapi.core.OpenInjectionStep])` | Parses Java/Kotlin open steps |
| Scala | `Utility.banner(steps: Array[io.gatling.javaapi.core.ClosedInjectionStep])` | Parses Java/Kotlin closed steps |
| Scala | `Utility.diagnostics()` | Emits Java version/vendor, OS/arch, timezone, working dir, max/total/free heap, and redacted JVM input args |
| Java / Kotlin | `Utility.banner()` | Same as Scala `Utility.banner()` |
| Java / Kotlin | `Utility.banner(OpenInjectionStep... steps)` | Parses Java/Kotlin open injection steps |
| Java / Kotlin | `Utility.banner(ClosedInjectionStep... steps)` | Parses Java/Kotlin closed injection steps |
| Java / Kotlin | `Utility.diagnostics()` | Same as Scala `Utility.diagnostics()` |
