# Build Your First Gatling Simulation with Picatinny

In this tutorial, you will create a working Gatling `3.13.x` simulation using Picatinny configuration, Faker test-data feeders, and the startup banner. You can follow the steps in Scala (`sbt`), Java (`Maven`), or Kotlin (`Gradle`).

## Prerequisites

- Java `17+` installed.
- An existing Gatling `3.13.x` project (or one generated with `galaxio template init gatling/scala-sbt`, `gatling/java-maven`, or `gatling/kotlin-gradle`).
- A local HTTP endpoint to test against (for example `http://localhost:8080`).

## Step 1: Add the Picatinny Dependency

Replace `VERSION` with the latest `1.x` release tag (for example `1.31.0`):

**Scala (`build.sbt`):**

```scala
libraryDependencies += "org.galaxio" %% "gatling-picatinny" % "VERSION" % Test
```

**Java (`pom.xml`):**

```xml
<dependency>
  <groupId>org.galaxio</groupId>
  <artifactId>gatling-picatinny_2.13</artifactId>
  <version>VERSION</version>
  <scope>test</scope>
</dependency>
```

**Kotlin (`build.gradle.kts`):**

```kotlin
gatling("org.galaxio:gatling-picatinny_2.13:VERSION")
```

## Step 2: Create `simulation.conf`

Create `src/test/resources/simulation.conf` (or `src/gatling/resources/simulation.conf` for Kotlin Gradle):

```hocon
baseUrl = "http://localhost:8080"
intensity = "60 rpm"
rampDuration = 10 seconds
stageDuration = 20 seconds

picatinny.startup.banner.enabled = true
picatinny.diagnostics.enabled = false
```

## Step 3: Add `logback.xml`

Create `src/test/resources/logback.xml` (or `src/gatling/resources/logback.xml` for Kotlin Gradle) so the startup banner renders without line prefixes:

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

## Step 4: Write the Simulation

Create your simulation using `SimulationConfig`, `GeneratedFeeder`, and `Utility.banner`:

**Scala (`src/test/scala/perf/FirstSimulation.scala`):**

```scala
package perf

import io.gatling.core.Predef._
import io.gatling.http.Predef._
import org.galaxio.gatling.config.SimulationConfig._
import org.galaxio.gatling.feeders.faker._
import org.galaxio.gatling.feeders.faker.Predef._
import org.galaxio.gatling.utils.Utility

class FirstSimulation extends Simulation {
  val httpProtocol = http.baseUrl(baseUrl)

  val userFeeder = GeneratedFeeder(
    "requestId" -> Faker.uuid.string,
    "email"     -> Faker.internet.email(),
  )

  val scn = scenario("First Simulation")
    .feed(userFeeder)
    .exec(
      http("ping")
        .get("/")
        .header("X-Request-Id", "#{requestId}")
        .queryParam("email", "#{email}"),
    )

  val injection = (
    rampUsersPerSec(0).to(intensity).during(rampDuration),
    constantUsersPerSec(intensity).during(stageDuration),
  )

  Utility.banner(injection)

  setUp(scn.inject(injection._1, injection._2)).protocols(httpProtocol)
}
```

**Java (`src/test/java/perf/FirstSimulation.java`):**

```java
package perf;

import io.gatling.javaapi.core.*;
import io.gatling.javaapi.http.*;
import org.galaxio.gatling.javaapi.Utility;

import java.util.Iterator;
import java.util.Map;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;
import static org.galaxio.gatling.javaapi.FakerApi.*;
import static org.galaxio.gatling.javaapi.Feeders.GeneratedFeeder;
import static org.galaxio.gatling.javaapi.SimulationConfig.*;

public class FirstSimulation extends Simulation {
    HttpProtocolBuilder httpProtocol = http.baseUrl(baseUrl());

    Iterator<Map<String, Object>> userFeeder = GeneratedFeeder(
        field("requestId", uuidString()),
        field("email", email())
    );

    ScenarioBuilder scn = scenario("First Simulation")
        .feed(userFeeder)
        .exec(
            http("ping")
                .get("/")
                .header("X-Request-Id", "#{requestId}")
                .queryParam("email", "#{email}")
        );

    {
        OpenInjectionStep[] injection = {
            rampUsersPerSec(0).to(intensity()).during(rampDuration()),
            constantUsersPerSec(intensity()).during(stageDuration())
        };

        Utility.banner(injection);

        setUp(scn.injectOpen(injection)).protocols(httpProtocol);
    }
}
```

**Kotlin (`src/gatling/kotlin/perf/FirstSimulation.kt`):**

```kotlin
package perf

import io.gatling.javaapi.core.CoreDsl.*
import io.gatling.javaapi.core.OpenInjectionStep
import io.gatling.javaapi.core.Simulation
import io.gatling.javaapi.http.HttpDsl.http
import org.galaxio.gatling.javaapi.FakerApi.*
import org.galaxio.gatling.javaapi.Feeders.GeneratedFeeder
import org.galaxio.gatling.javaapi.SimulationConfig.*
import org.galaxio.gatling.javaapi.Utility

class FirstSimulation : Simulation() {
    private val httpProtocol = http.baseUrl(baseUrl())

    private val userFeeder = GeneratedFeeder(
        field("requestId", uuidString()),
        field("email", email()),
    )

    private val scn = scenario("First Simulation")
        .feed(userFeeder)
        .exec(
            http("ping")
                .get("/")
                .header("X-Request-Id", "#{requestId}")
                .queryParam("email", "#{email}"),
        )

    init {
        val injection = arrayOf<OpenInjectionStep>(
            rampUsersPerSec(0.0).to(intensity()).during(rampDuration()),
            constantUsersPerSec(intensity()).during(stageDuration()),
        )

        Utility.banner(*injection)

        setUp(scn.injectOpen(*injection)).protocols(httpProtocol)
    }
}
```

## Step 5: Run the Simulation and Override Parameters

Run the simulation using your build tool, passing `-D` properties to override `simulation.conf`:

**Scala (`sbt`):**

```bash
sbt -DbaseUrl=http://localhost:8080 -Dintensity="120 rpm" 'Gatling/testOnly perf.FirstSimulation'
```

**Java (`Maven`):**

```bash
mvn gatling:test -Dgatling.simulationClass=perf.FirstSimulation -DbaseUrl=http://localhost:8080
```

**Kotlin (`Gradle`):**

```bash
./gradlew gatlingRun --simulation=perf.FirstSimulation -DbaseUrl=http://localhost:8080
```

You will see the Picatinny banner with the parsed `ramp` and `plateau` timeline and ASCII chart printed before Gatling begins executing requests.

## Next Steps

- Continue to [Create an Authenticated Checkout Simulation](authenticated-checkout-flow.md) to add JWT signing, JSON body templates, transactions, and OpenNFR assertions.
- Browse the [How-to Guides](../how-to/README.md) for task-specific recipes.
