# Getting Started with Gatling Picatinny

This tutorial walks you through building a complete Gatling simulation using Picatinny in **Scala**, **Java**, or **Kotlin**. By the end, you will have a runnable simulation that loads shared configuration, renders an aligned SLF4J startup banner, feeds virtual users with `Faker` data, signs requests with a JWT, and records a pause-inclusive transaction.

## Prerequisites

- **Java 17 or newer**
- **Scala 2.13** (for Scala projects; Picatinny targets `2.13.18`)
- **Gatling `3.13.x`** (tested against `3.13.5`)
- **sbt**, **Gradle**, or **Maven** with `gatling-picatinny` added as a `Test` / `gatling` dependency (see [Installation](../../README.md#installation))

## Step 1: Create `simulation.conf`

Create `src/test/resources/simulation.conf` (or `src/gatling/resources/simulation.conf` in Gradle Kotlin projects). `SimulationConfig` reads this file on first access and lets JVM `-D` system properties override any key.

```hocon
baseUrl = "http://localhost:8080"
intensity = "60 rpm"
stagesNumber = 2
rampDuration = 10 seconds
stageDuration = 30 seconds

picatinny.startup.banner.enabled = true
picatinny.diagnostics.enabled = false
```

- `intensity = "60 rpm"` converts to `1.0` requests per second (`rps`, `rpm`, and `rph` are supported).
- `testDuration` is optional; when omitted, `SimulationConfig` computes `(rampDuration + stageDuration) * stagesNumber`.

## Step 2: Configure SLF4J logging for the banner

Picatinny emits its startup banner and diagnostics through **SLF4J** under the logger `org.galaxio.gatling.diagnostics` and deliberately ships no `logback.xml`. Create `src/test/resources/logback.xml` with a prefix-free `BANNER` appender so the ASCII chart stays aligned:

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

## Step 3: Write the simulation

Pick the tab for your language. Each example wires `SimulationConfig`, `Utility.banner(...)`, `Faker` + `GeneratedFeeder`, `Jwt`, and `SimulationWithTransactions`.

### Scala

```scala
package example

import io.gatling.core.Predef._
import io.gatling.http.Predef._
import org.galaxio.gatling.config.SimulationConfig._
import org.galaxio.gatling.feeders.faker.Predef._
import org.galaxio.gatling.feeders.faker._
import org.galaxio.gatling.transactions.Predef._
import org.galaxio.gatling.utils.Utility
import org.galaxio.gatling.utils.jwt._

class FirstPicatinnySimulation extends SimulationWithTransactions {

  private val httpProtocol = http.baseUrl(baseUrl)

  private val users = GeneratedFeeder(
    "userId" -> Faker.uuid.string,
    "email"  -> Faker.internet.email(),
    "phone"  -> Faker.phone.mobile(Country.RU, PhoneFormatMode.E164),
  )

  private val tokenGenerator = jwt("HS256", "demo-secret")
    .defaultHeader
    .payload("""{"sub":"#{userId}","email":"#{email}"}""")

  private val scn = scenario("Checkout Flow")
    .feed(users)
    .exec(_.setJwtAsBearer(tokenGenerator))
    .startTransaction("checkout-flow")
    .exec(
      http("create-order")
        .post("/orders")
        .header("Authorization", "#{Authorization}")
        .body(StringBody("""{"userId":"#{userId}","phone":"#{phone}"}"""))
        .asJson
        .check(status.is(200)),
    )
    .pause(1)
    .endTransaction("checkout-flow")

  private val injection = (
    rampUsersPerSec(0).to(intensity).during(rampDuration),
    constantUsersPerSec(intensity).during(stageDuration),
  )

  Utility.banner(injection)

  setUp(scn.inject(injection._1, injection._2))
    .protocols(httpProtocol)
    .maxDuration(testDuration)
}
```

### Java

```java
package example;

import io.gatling.javaapi.core.OpenInjectionStep;
import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.http.HttpProtocolBuilder;
import org.galaxio.gatling.javaapi.SimulationWithTransactions;
import org.galaxio.gatling.javaapi.Transactions;
import org.galaxio.gatling.javaapi.Utility;
import org.galaxio.gatling.javaapi.utils.Jwt;
import org.galaxio.gatling.utils.jwt.JwtGeneratorBuilder;

import java.util.Iterator;
import java.util.Map;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;
import static org.galaxio.gatling.javaapi.FakerApi.*;
import static org.galaxio.gatling.javaapi.Feeders.GeneratedFeeder;
import static org.galaxio.gatling.javaapi.SimulationConfig.*;

public final class FirstPicatinnySimulation extends SimulationWithTransactions {

    private final HttpProtocolBuilder httpProtocol = http.baseUrl(baseUrl());

    private final Iterator<Map<String, Object>> users = GeneratedFeeder(
        field("userId", uuidString()),
        field("email", email()),
        field("phone", phoneMobile(countryRU(), phoneFormatE164()))
    );

    private final JwtGeneratorBuilder tokenGenerator = Jwt.jwt("HS256", "demo-secret")
        .defaultHeader()
        .payload("{\"sub\":\"#{userId}\",\"email\":\"#{email}\"}");

    private final ScenarioBuilder scn = scenario("Checkout Flow")
        .feed(users)
        .exec(Jwt.setJwtAsBearer(tokenGenerator))
        .exec(Transactions.startTransaction("checkout-flow"))
        .exec(
            http("create-order")
                .post("/orders")
                .header("Authorization", "#{Authorization}")
                .body(StringBody("{\"userId\":\"#{userId}\",\"phone\":\"#{phone}\"}"))
                .asJson()
                .check(status().is(200))
        )
        .pause(1)
        .exec(Transactions.endTransaction("checkout-flow"));

    {
        OpenInjectionStep[] injection = {
            rampUsersPerSec(0).to(intensity()).during(rampDuration()),
            constantUsersPerSec(intensity()).during(stageDuration())
        };

        Utility.banner(injection);

        setUp(scn.injectOpen(injection))
            .protocols(httpProtocol)
            .maxDuration(testDuration());
    }
}
```

### Kotlin

```kotlin
package example

import io.gatling.javaapi.core.CoreDsl.*
import io.gatling.javaapi.core.OpenInjectionStep
import io.gatling.javaapi.http.HttpDsl.*
import org.galaxio.gatling.javaapi.FakerApi.*
import org.galaxio.gatling.javaapi.Feeders.GeneratedFeeder
import org.galaxio.gatling.javaapi.SimulationConfig.*
import org.galaxio.gatling.javaapi.SimulationWithTransactions
import org.galaxio.gatling.javaapi.Transactions
import org.galaxio.gatling.javaapi.Utility
import org.galaxio.gatling.javaapi.utils.Jwt

class FirstPicatinnySimulation : SimulationWithTransactions() {

    private val httpProtocol = http.baseUrl(baseUrl())

    private val users = GeneratedFeeder(
        field("userId", uuidString()),
        field("email", email()),
        field("phone", phoneMobile(countryRU(), phoneFormatE164())),
    )

    private val tokenGenerator = Jwt.jwt("HS256", "demo-secret")
        .defaultHeader()
        .payload("""{"sub":"#{userId}","email":"#{email}"}""")

    private val scn = scenario("Checkout Flow")
        .feed(users)
        .exec(Jwt.setJwtAsBearer(tokenGenerator))
        .exec(Transactions.startTransaction("checkout-flow"))
        .exec(
            http("create-order")
                .post("/orders")
                .header("Authorization", "#{Authorization}")
                .body(StringBody("""{"userId":"#{userId}","phone":"#{phone}"}"""))
                .asJson()
                .check(status().shouldBe(200)),
        )
        .pause(1)
        .exec(Transactions.endTransaction("checkout-flow"))

    init {
        val injection = arrayOf<OpenInjectionStep>(
            rampUsersPerSec(0.0).to(intensity()).during(rampDuration()),
            constantUsersPerSec(intensity()).during(stageDuration()),
        )

        Utility.banner(*injection)

        setUp(scn.injectOpen(*injection))
            .protocols(httpProtocol)
            .maxDuration(testDuration())
    }
}
```

## Step 4: Run and override configuration

Run the simulation and override values from the command line without editing `simulation.conf`:

```bash
# sbt
sbt -DbaseUrl=http://localhost:8080 -Dintensity="120 rpm" "Gatling/testOnly *FirstPicatinnySimulation"

# Maven
mvn gatling:test -DbaseUrl=http://localhost:8080 -Dintensity="120 rpm"

# Gradle
./gradlew gatlingRun -DbaseUrl=http://localhost:8080 -Dintensity="120 rpm"
```

When the run starts, you will see the `Picatinny Gatling Run` banner containing your `Base URL`, parsed `Workload` intensity, `Timeline`, and an `ASCII preview` chart.

## Next steps

- Tour the full multi-language simulations in [Working with Examples](examples.md).
- Learn how to enrich CSV feeders in [Feeders & Test Data](../how-to/feeders-and-test-data.md).
- Enforce YAML-defined SLOs with [Transactions & Assertions](../how-to/transactions-and-assertions.md).
