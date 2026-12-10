# Logging and secret masking

Gatling Picatinny emits all configuration, startup banner, and diagnostic
output through SLF4J (`scala-logging`) and ships no `logback.xml` on its
classpath. You control log routing, formatting, and additional redaction rules
from your own project.

## Recommended `logback.xml` configuration

Gatling Picatinny writes the startup banner and JVM diagnostics as single log
events under the `org.galaxio.gatling.diagnostics` logger. Binding that logger
to a bare `%msg%n` console appender with `additivity="false"` keeps the ASCII
chart aligned without timestamps or level prefixes while preserving standard
formatting on all other logs.

Add `src/test/resources/logback.xml` to your test project:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<configuration>
    <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>%d{HH:mm:ss.SSS} [%-5level] %logger{20} - %msg%n%rEx</pattern>
        </encoder>
    </appender>

    <!-- Banner/diagnostics: prefix-free, single event, suppressible by level. -->
    <appender name="BANNER" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>%msg%n</pattern>
        </encoder>
    </appender>

    <logger name="org.galaxio.gatling.diagnostics" level="INFO" additivity="false">
        <appender-ref ref="BANNER"/>
    </logger>

    <root level="ERROR">
        <appender-ref ref="CONSOLE"/>
    </root>
</configuration>
```

You can inspect the runnable copy of this file in
[`examples/scala-sbt-example/src/test/resources/logback.xml`](../examples/scala-sbt-example/src/test/resources/logback.xml).

## Toggle banner and diagnostics output

Use Gatling Picatinny's configuration flags to enable or suppress banner and
diagnostics emission instead of altering logger levels.

| Property | Default | Controls |
|---|---|---|
| `picatinny.startup.banner.enabled` | `true` | Startup workload banner |
| `picatinny.diagnostics.enabled` | `false` | JVM and runtime diagnostics block |

Set these flags in `simulation.conf` or override them on the command line:

```bash
sbt -Dpicatinny.startup.banner.enabled=false -Dpicatinny.diagnostics.enabled=true 'Gatling/testOnly *'
```

If you don't control `simulation.conf`, you can suppress output at the logging
backend level by setting `org.galaxio.gatling.diagnostics` to `OFF` or `WARN`, or
by passing `-Dlogback.configurationFile=...`. A `logback-test.xml` file on the
test classpath takes precedence over `logback.xml`.

## Secret masking

Gatling Picatinny redacts secrets at every config log, diagnostics print, and
exception sink using `ConfigValueMasking`. Sensitivity is evaluated on the key's
**last path segment** across camelCase, snake_case, and kebab-case word
boundaries rather than raw substring matching.

Redaction covers these cases:

- **Built-in secret words:** `password`, `passwd`, `pwd`, `secret`, `token`,
  `credential`, `credentials`, `passphrase`, `authorization`, `bearer`,
  `apiKey`, `privateKey`, `clientSecret`, `accessKey`, and `secretKey` (plus
  separator-less suffixes such as `dbpassword` or `accesstoken`).
- **Benign structural compounds left visible:** Keys whose secret word is
  followed by a metadata noun such as `bucket`, `size`, `count`, `limit`,
  `length`, `timeout`, `ttl`, `interval`, `expiry`, `rotation`, or `age` (for
  example, `tokenBucketSize` or `passwordLength`), as well as non-matching words
  like `secretariat`, `apiKeyboard`, and `roleId`.
- **Nested config blocks:** Every leaf in a `Config` block is printed and
  masked individually by its own leaf path.
- **URLs and JVM arguments:** `baseUrl` values strip `user:password@` userinfo
  before logging, and `Diagnostics` redacts values of `-Dkey=value` or
  `-Dkey:value` JVM flags when `key` is sensitive.
- **JWT signing keys:** `StringSecret` and `AsymmetricKey` render as
  `StringSecret(******)` and `AsymmetricKey(******)`.

### Add project-specific sensitive keys

You can extend the built-in term set in `simulation.conf` under
`picatinny.redaction`. User-supplied terms are merged with the built-in floor so
built-in protections cannot be removed.

```hocon
picatinny.redaction {
  additionalSensitiveKeys = ["myCorpToken", "internalPass"]
  replacement = "******"   # optional; defaults to "******"
}
```

## Startup banner and diagnostics

Call `Utility.banner(...)` and `Utility.diagnostics()` from your simulation
class. Pass the same Gatling open or closed injection steps you pass to
`inject` or `injectOpen` so the banner parses the real injection profile; call
`Utility.banner()` with no arguments to fall back to `simulation.conf`.

Scala:

```scala
import io.gatling.core.Predef._
import org.galaxio.gatling.config.SimulationConfig._
import org.galaxio.gatling.utils.Utility

class Stability extends Simulation {
  val injectionProfile = (
    rampUsersPerSec(0).to(intensity).during(rampDuration),
    constantUsersPerSec(intensity).during(stageDuration),
  )

  Utility.banner(injectionProfile)
  Utility.diagnostics()

  setUp(
    scn.inject(injectionProfile._1, injectionProfile._2),
  ).protocols(http.baseUrl(baseUrl))
}
```

Java:

```java
import io.gatling.javaapi.core.OpenInjectionStep;
import io.gatling.javaapi.core.Simulation;
import org.galaxio.gatling.javaapi.Utility;
import static io.gatling.javaapi.core.CoreDsl.constantUsersPerSec;
import static io.gatling.javaapi.core.CoreDsl.rampUsersPerSec;
import static org.galaxio.gatling.javaapi.SimulationConfig.*;

public final class Stability extends Simulation {
    {
        OpenInjectionStep[] injectionProfile = {
            rampUsersPerSec(0).to(intensity()).during(rampDuration()),
            constantUsersPerSec(intensity()).during(stageDuration())
        };

        Utility.banner(injectionProfile);
        Utility.diagnostics();

        setUp(scn.injectOpen(injectionProfile));
    }
}
```

Kotlin:

```kotlin
import io.gatling.javaapi.core.CoreDsl.constantUsersPerSec
import io.gatling.javaapi.core.CoreDsl.rampUsersPerSec
import io.gatling.javaapi.core.OpenInjectionStep
import io.gatling.javaapi.core.Simulation
import org.galaxio.gatling.javaapi.Utility
import org.galaxio.gatling.javaapi.SimulationConfig.*

class Stability : Simulation() {
    init {
        val injectionProfile = arrayOf<OpenInjectionStep>(
            rampUsersPerSec(0.0).to(intensity()).during(rampDuration()),
            constantUsersPerSec(intensity()).during(stageDuration()),
        )

        Utility.banner(*injectionProfile)
        Utility.diagnostics()

        setUp(scn.injectOpen(*injectionProfile))
    }
}
```

When enabled, `Utility.banner(...)` renders the simulation name, redacted base
URL, workload summary, timeline, and an ASCII chart:

```text
================================================================================
 Picatinny Gatling Run
================================================================================
 Simulation   : Stability
 Base URL     : http://localhost

 Workload
   intensity      : 1.00 rps
   profile        : provided-open-injection
   ramp duration  : 1m
   stage duration : 5m
   total duration : 6m

 Timeline
   00:00 - 01:00  ramp   0.00 -> 1.00 rps
   01:00 - 06:00  plateau  1.00 rps

 ASCII preview
   rps
    1.00 |           //___________________________________________________________
    0.89 |          /
    0.78 |         /
    0.67 |        /
    0.56 |      //
    0.44 |     /
    0.33 |    /
    0.22 |   /
    0.11 | //
    0.00 |/
         +------------------------------------------------------------------------
          00:00                                                            06:00
================================================================================
```

## Migration from 1.22.x and earlier to 1.23.0+

Version `1.23.0` introduced SLF4J banner emission, removed the bundled
`logback.xml`, and switched secret masking from substring matching to whole-word
segment matching.

| Behavior | Before (`<= 1.22.x`) | Current (`1.23.0+`) |
|---|---|---|
| Banner and diagnostics sink | `println` to `stdout` | `logger.info` under `org.galaxio.gatling.diagnostics` |
| Bundled `logback.xml` | Shipped inside library jar | Removed; configure `src/test/resources/logback.xml` in your project |
| `tokenBucketSize`, `apiKeyboard`, `secretariat` | Masked (substring match) | Visible (whole-word / benign-tail rule) |
| `passwordHash`, `tokenValue`, `secret_id` | Visible (missed) | Masked |

For full upgrade guidance across releases, see the
[Migration guide](migration.md).

## Next steps

Configure workload parameters or inspect a complete runnable `logback.xml`:

- Review all config getters and workload defaults in
  [Configuration](configuration.md).
- Inspect the working logging setup in [Examples and testing](examples.md).
