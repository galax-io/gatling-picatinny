# Configuration

`SimulationConfig` loads shared simulation settings (such as `baseUrl`,
`intensity`, and stage durations) and custom parameters from `simulation.conf`.
Values are overridden by JVM `-D` system properties, validated when first read,
and masked in logs when their key name matches a sensitive term.

## Import `SimulationConfig`

Import the `SimulationConfig` members for your simulation language.

Scala:

```scala
import org.galaxio.gatling.config.SimulationConfig._
```

Java:

```java
import static org.galaxio.gatling.javaapi.SimulationConfig.*;
```

Kotlin:

```kotlin
import org.galaxio.gatling.javaapi.SimulationConfig.*
```

## Built-in workload settings

`SimulationConfig` exposes standard workload and endpoint fields from
`simulation.conf`. Each field is evaluated lazily on first access and cached for
the simulation run.

| Field | Key in `simulation.conf` | Type (Scala / Java) | Validation and default |
|---|---|---|---|
| Base HTTP URL | `baseUrl` | `String` | Required |
| Base auth URL | `baseAuthUrl` | `String` | Required |
| WebSocket URL | `wsBaseUrl` | `String` | Required |
| Stages count | `stagesNumber` | `Int` / `Integer` | Must be `> 0`; defaults to `1` |
| Ramp duration | `rampDuration` | `FiniteDuration` / `Duration` | Must be `>= 0` |
| Stage duration | `stageDuration` | `FiniteDuration` / `Duration` | Must be `> 0` |
| Test duration | `testDuration` | `FiniteDuration` / `Duration` | Must be `> 0`; defaults to `(rampDuration + stageDuration) * stagesNumber` |
| Intensity | `intensity` | `Double` (in requests/sec) | Must resolve to `> 0`; accepts `rps`, `rpm`, `rph` (defaults to `rps`) |

Use these fields directly in your Gatling `setUp` block.

Scala:

```scala
import org.galaxio.gatling.config.SimulationConfig._

val testPlan = List(
  rampUsersPerSec(0).to(intensity).during(rampDuration),
  constantUsersPerSec(intensity).during(stageDuration),
)
```

Java:

```java
import static org.galaxio.gatling.javaapi.SimulationConfig.*;

SomeScenario.scn.injectOpen(
  incrementUsersPerSec(intensity() / stagesNumber())
    .times(stagesNumber())
    .eachLevelLasting(stageDuration())
    .separatedByRampsLasting(rampDuration())
    .startingFrom(0.0)
);
```

Kotlin:

```kotlin
import org.galaxio.gatling.javaapi.SimulationConfig.*

SomeScenario.scn.injectOpen(
  incrementUsersPerSec(intensity() / stagesNumber())
    .times(stagesNumber())
    .eachLevelLasting(stageDuration())
    .separatedByRampsLasting(rampDuration())
    .startingFrom(0.0)
)
```

## Read custom parameters

Define custom keys in `src/test/resources/simulation.conf` using HOCON syntax.

```hocon
region = "eu-west"
retryLimit = 3
sampleRate = 0.25
timeout {
  requestTimeout = 30s
}
dryRun = false
enabledModules = ["billing", "checkout"]
client {
  connectTimeout = 10 seconds
}
```

Use the typed getters to read required or optional parameters. Required getters
throw `SimulationConfigException` if the key is missing or has an incompatible
type; optional getters return `None` in Scala and `Optional.empty()` in Java and
Kotlin.

Scala:

```scala
import org.galaxio.gatling.config.SimulationConfig._
import scala.concurrent.duration._

val region = getStringParam("region")
val retryLimit = getIntParam("retryLimit")
val sampleRate = getDoubleParam("sampleRate")
val requestTimeout = getDurationParam("timeout.requestTimeout")
val dryRun = getBooleanParam("dryRun")
val modules = getStringListParam("enabledModules")
val clientConfig = getConfigParam("client")

val optionalEnv = getOptStringParam("environment")
val regionWithDefault = getStringParam("region", "us-east")
val retriesWithDefault = getIntParam("retryLimit", 1)
val timeoutWithDefault = getDurationParam("timeout.requestTimeout", 15.seconds)
```

Java:

```java
import static org.galaxio.gatling.javaapi.SimulationConfig.*;

String region = getStringParam("region");
int retryLimit = getIntParam("retryLimit");
double sampleRate = getDoubleParam("sampleRate");
Duration requestTimeout = getDurationParam("timeout.requestTimeout");
boolean dryRun = getBooleanParam("dryRun");
List<String> modules = getStringListParam("enabledModules");
Config clientConfig = getConfigParam("client");

Optional<String> optionalEnv = getOptStringParam("environment");
```

Kotlin:

```kotlin
import org.galaxio.gatling.javaapi.SimulationConfig.*

val region = getStringParam("region")
val retryLimit = getIntParam("retryLimit")
val sampleRate = getDoubleParam("sampleRate")
val requestTimeout = getDurationParam("timeout.requestTimeout")
val dryRun = getBooleanParam("dryRun")
val modules = getStringListParam("enabledModules")
val clientConfig = getConfigParam("client")

val optionalEnv = getOptStringParam("environment")
```

<!-- prettier-ignore -->
> [!NOTE]
> The Scala `SimulationConfig` object also provides two-argument overloads
> (`getStringParam(path, default)`, `getIntParam(path, default)`,
> `getDoubleParam(path, default)`, `getDurationParam(path, default)`,
> `getBooleanParam(path, default)`, `getStringListParam(path, default)`, and
> `getConfigParam(path, default)`). In Java and Kotlin, use `getOpt*Param` with
> `.orElse(...)` for fallback defaults.

## Override settings with system properties

JVM system properties take precedence over `simulation.conf`, which lets you
change target hosts or load intensity in CI without editing files.

```bash
sbt -DbaseUrl=https://test.example.org -Dintensity="120 rpm" 'Gatling/testOnly *'
```

## Convert intensity units with `IntensityConverter`

`IntensityConverter` converts `rph` (requests per hour) and `rpm` (requests per
minute) to requests per second (`rps`), and parses string intensities such as
`"0.25 rps"` or `"60 rpm"`.

Scala:

```scala
import org.galaxio.gatling.utils.IntensityConverter._

val ratePerSec = 120.0.rpm       // 2.0 rps
val hourlyRate = 3600.0.rph      // 1.0 rps
val parsed = getIntensityFromString("60 rpm")
```

Java and Kotlin:

```java
import org.galaxio.gatling.javaapi.utils.IntensityConverter;

double ratePerSec = IntensityConverter.rpm(120.0);
double hourlyRate = IntensityConverter.rph(3600.0);
double parsed = IntensityConverter.getIntensityFromString("60 rpm");
```

## Secret masking when config values are logged

Gatling Picatinny logs config values as you read them. When a key's last path
segment matches a sensitive term (such as `password`, `secret`, `token`,
`apiKey`, `clientSecret`, `bearer`, `authorization`, `passphrase`, or
`credential`), the logged value is masked as `******`. Nested `Config` blocks
are logged leaf by leaf so a benign parent key cannot expose a sensitive child.

## Next steps

Explore logging and diagnostic configuration for your simulation settings:

- Configure SLF4J, `logback.xml`, and custom sensitive keys in
  [Logging and secret masking](logging.md).
- Wire `SimulationConfig` into the startup banner using `Utility.banner(...)` as
  described in [Logging and secret masking](logging.md#startup-banner-and-diagnostics).
