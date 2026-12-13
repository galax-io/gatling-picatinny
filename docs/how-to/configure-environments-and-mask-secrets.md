# Configure Environment Overrides and Mask Custom Secrets

Use this guide when you need to parameterize a Gatling simulation per environment, format SLF4J banner and diagnostics output cleanly, and ensure custom secret config keys are redacted in logs.

## Override Simulation Parameters from the Command Line

1. Define defaults in `src/test/resources/simulation.conf`:

```hocon
baseUrl = "http://localhost:8080"
baseAuthUrl = "http://localhost:8081"
wsBaseUrl = "ws://localhost:8080/ws"
intensity = "60 rpm"
stagesNumber = 2
rampDuration = 1 minute
stageDuration = 5 minutes

auth.clientSecret = "dev-secret"
client.timeout = 10 seconds
```

2. Read parameters in your simulation:

```scala
import org.galaxio.gatling.config.SimulationConfig._

val timeout = getDurationParam("client.timeout")
val region  = getOptStringParam("region").getOrElse("eu-west")
```

```java
import static org.galaxio.gatling.javaapi.SimulationConfig.*;

Duration timeout = getDurationParam("client.timeout");
String region = getOptStringParam("region").orElse("eu-west");
```

3. Override any key at runtime with `-D` JVM properties:

```bash
sbt -DbaseUrl=https://staging.example.org -Dintensity="120 rpm" 'Gatling/testOnly *'
```

## Render the Startup Banner and Diagnostics via SLF4J

Picatinny emits `Utility.banner(...)` and `Utility.diagnostics()` as single multi-line `INFO` events under the `org.galaxio.gatling.diagnostics` logger without bundling a `logback.xml`.

1. Add `src/test/resources/logback.xml` with a prefix-free appender for `org.galaxio.gatling.diagnostics`:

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

2. Pass your actual Gatling injection steps to `Utility.banner(...)` so the rendered timeline matches what `setUp` executes:

```scala
val injectionProfile = (
  rampUsersPerSec(0).to(intensity).during(rampDuration),
  constantUsersPerSec(intensity).during(stageDuration),
)

Utility.banner(injectionProfile)
Utility.diagnostics()
```

3. Toggle banner or JVM diagnostics per run with Picatinny flags rather than editing `logback.xml`:

```bash
sbt -Dpicatinny.startup.banner.enabled=false -Dpicatinny.diagnostics.enabled=true 'Gatling/testOnly *'
```

## Extend Secret Masking for Custom Config Keys

To mask project-specific key names in config logs and redacted `-D` JVM arguments, add them to `picatinny.redaction.additionalSensitiveKeys` in `simulation.conf`:

```hocon
picatinny.redaction {
  additionalSensitiveKeys = ["tenantRef", "signingSalt"]
  replacement = "******"
}
```

Built-in sensitive terms (`password`, `secret`, `token`, `apiKey`, `clientSecret`, and others) always remain active and are merged with your list. See the [Configuration and Diagnostics Reference](../reference/configuration-and-diagnostics.md) for all keys and matching rules.
