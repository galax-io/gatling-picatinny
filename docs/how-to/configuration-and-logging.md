# How to Configure Simulations, Logging, and Secret Masking

Use this guide when you need to share configuration across scenarios, override settings in CI, render or suppress the SLF4J startup banner, or redact custom secret keys in logs.

For full signatures and built-in key lists, see the [Configuration & Diagnostics Reference](../reference/configuration-and-diagnostics.md).

## Read shared defaults and custom parameters

Define defaults in `src/test/resources/simulation.conf` (HOCON):

```hocon
baseUrl = "http://localhost:8080"
baseAuthUrl = "http://localhost:8081"
wsBaseUrl = "ws://localhost:8080/ws"

intensity = "60 rpm"
stagesNumber = 2
rampDuration = 1 minute
stageDuration = 5 minutes

client {
  timeout = 10 seconds
  apiKey = "dev-key"
}
featureFlags = ["fast-checkout", "audit"]
```

Read them via `SimulationConfig`:

### Scala

```scala
import org.galaxio.gatling.config.SimulationConfig._

val url = baseUrl
val timeout = getDurationParam("client.timeout")
val flags = getStringListParam("featureFlags")
val region = getStringParam("region", "eu-west-1") // fallback when absent
val optionalTag = getOptStringParam("runTag")        // Option[String]
```

### Java

```java
import static org.galaxio.gatling.javaapi.SimulationConfig.*;

String url = baseUrl();
java.time.Duration timeout = getDurationParam("client.timeout");
java.util.List<String> flags = getStringListParam("featureFlags");
java.util.Optional<String> optionalTag = getOptStringParam("runTag");
```

### Kotlin

```kotlin
import org.galaxio.gatling.javaapi.SimulationConfig.*

val url = baseUrl()
val timeout = getDurationParam("client.timeout")
val flags = getStringListParam("featureFlags")
val optionalTag = getOptStringParam("runTag")
```

> **Java/Kotlin note:** The `org.galaxio.gatling.javaapi.SimulationConfig` facade exposes `get*Param(path)` and `getOpt*Param(path)`. Two-argument default-value overloads (`getStringParam(path, default)`) are Scala-only; in Java/Kotlin use `getOpt*Param(path).orElse(defaultValue)`.

## Override values per environment with `-D`

JVM system properties take precedence over `simulation.conf`:

```bash
sbt -DbaseUrl=https://staging.example.org -Dintensity="120 rpm" "Gatling/testOnly *"
```

## Configure SLF4J / Logback for the startup banner

`Utility.banner(...)` and `Utility.diagnostics()` log a single multi-line event to the SLF4J logger `org.galaxio.gatling.diagnostics`. Picatinny ships **no** `logback.xml` on its classpath, so add `src/test/resources/logback.xml` with a prefix-free `%msg%n` appender for `org.galaxio.gatling.diagnostics`:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<configuration>
    <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>%d{HH:mm:ss.SSS} [%-5level] %logger{20} - %msg%n%rEx</pattern>
        </encoder>
    </appender>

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

The runnable copy used by the Scala example lives at [`examples/scala-sbt-example/src/test/resources/logback.xml`](../../examples/scala-sbt-example/src/test/resources/logback.xml).

## Emit and toggle the startup banner and diagnostics

Pass the same injection steps you give to `inject` / `injectOpen` / `injectClosed` so the banner parses the effective workload (calling `Utility.banner()` with no arguments falls back to `simulation.conf`):

```scala
import io.gatling.core.Predef._
import org.galaxio.gatling.config.SimulationConfig._
import org.galaxio.gatling.utils.Utility

val injection = (
  rampUsersPerSec(0).to(intensity).during(rampDuration),
  constantUsersPerSec(intensity).during(stageDuration),
)

Utility.banner(injection)
Utility.diagnostics()
```

In Java/Kotlin, pass `OpenInjectionStep...` or `ClosedInjectionStep...` to `org.galaxio.gatling.javaapi.Utility.banner(...)` (in Kotlin spread the array with `*injection`).

Control whether output is produced using Picatinny's config flags rather than changing logback levels:

```hocon
picatinny.startup.banner.enabled = true
picatinny.diagnostics.enabled = false
```

Override on the command line:

```bash
sbt -Dpicatinny.startup.banner.enabled=false -Dpicatinny.diagnostics.enabled=true "Gatling/testOnly *"
```

## Mask custom secret keys in logs and diagnostics

`SimulationConfig` logs every parameter when read, and `Utility.diagnostics()` logs JVM `-D` arguments. Sensitive values are automatically replaced with `******` when a key's last segment matches a built-in secret term (such as `password`, `secret`, `token`, `apiKey`, `clientSecret`, `bearer`, `authorization`, `passphrase`, `privateKey`, `accessKey`, `credential`), while benign keys like `roleId` and `tokenBucketSize` remain visible.

To mask additional project-specific keys or change the placeholder string, add `picatinny.redaction` to `simulation.conf`:

```hocon
picatinny.redaction {
  additionalSensitiveKeys = ["myCorpToken", "tenantRef"]
  replacement = "******"
}
```

User terms are **merged** with the built-in floor; you can extend masking, never weaken it.
