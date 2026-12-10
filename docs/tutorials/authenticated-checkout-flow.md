# Create an Authenticated Checkout Simulation with Transactions and OpenNFR

In this tutorial, you will build a multi-step checkout simulation that mints a bearer JWT once per virtual user, sends an escaped JSON payload via Picatinny's template DSL, wraps the workflow in a pause-inclusive transaction, and enforces SLAs using an OpenNFR `v0.8.0` YAML file.

## Prerequisites

- Completed [Build Your First Gatling Simulation with Picatinny](first-simulation.md).

## Step 1: Create the OpenNFR Requirements File

Create `src/test/resources/checkout-nfr.yaml` (or `src/gatling/resources/checkout-nfr.yaml` for Kotlin Gradle):

```yaml
apiVersion: opennfr.io/v1
kind: RequirementSet
metadata:
  name: checkout-service

spec:
  requirements:
    - name: run-health
      selector: {}
      guards:
        - {displayName: minimum requests, aggregation: count, op: gte, threshold: 1, unit: "{request}"}
      criteria:
        - {displayName: max error rate, bad: {error.type: "*"}, aggregation: rate, op: lt, threshold: 5, unit: "%"}
        - {displayName: p95 latency, metric: loadtest.request.duration, aggregation: p95, op: lt, threshold: 1000, unit: ms}
```

## Step 2: Create the Simulation Class

Extend `SimulationWithTransactions` instead of `Simulation`, configure the JWT generator, and assemble the scenario:

**Scala (`src/test/scala/perf/CheckoutSimulation.scala`):**

```scala
package perf

import io.gatling.core.Predef._
import io.gatling.http.Predef._
import org.galaxio.gatling.assertions.opennfr.OpenNfrAssertions
import org.galaxio.gatling.config.SimulationConfig._
import org.galaxio.gatling.feeders.faker._
import org.galaxio.gatling.feeders.faker.Predef._
import org.galaxio.gatling.templates.HttpBodyExt._
import org.galaxio.gatling.templates.Syntax._
import org.galaxio.gatling.transactions.Predef._
import org.galaxio.gatling.utils.jwt._

import scala.concurrent.duration._

class CheckoutSimulation extends SimulationWithTransactions {
  private val nfr          = OpenNfrAssertions.fromYaml("src/test/resources/checkout-nfr.yaml").toSeq
  private val httpProtocol = http.baseUrl(baseUrl)

  private val jwtGen = jwt("HS256", "tutorial-secret")
    .defaultHeader
    .claims(
      ClaimsBuilder()
        .issuer("checkout-perf")
        .subject("#{userId}")
        .expiresIn(5.minutes)
        .issuedAtNow,
    )

  private val ordersFeeder = GeneratedFeeder(
    "userId" -> Faker.uuid.string,
    "sku"    -> Faker.commerce.sku(),
  )

  private val scn = scenario("Checkout Flow")
    .feed(ordersFeeder)
    .exec(_.setJwtAsBearer(jwtGen))
    .startTransaction("checkout-e2e")
    .exec(
      http("create-order")
        .post("/orders")
        .header("Authorization", "#{Authorization}")
        .jsonBody(
          "userId",
          "sku",
          "quantity" - 1,
        )
        .check(status.is(200)),
    )
    .pause(1.second)
    .exec(
      http("get-order-status")
        .get("/orders/latest")
        .header("Authorization", "#{Authorization}")
        .check(status.is(200)),
    )
    .endTransaction("checkout-e2e")

  setUp(scn.inject(atOnceUsers(5)))
    .protocols(httpProtocol)
    .assertions(nfr: _*)
}
```

**Java (`src/test/java/perf/CheckoutSimulation.java`):**

```java
package perf;

import io.gatling.javaapi.core.*;
import io.gatling.javaapi.http.*;
import org.galaxio.gatling.javaapi.OpenNfrAssertions;
import org.galaxio.gatling.javaapi.SimulationWithTransactions;
import org.galaxio.gatling.javaapi.Transactions;
import org.galaxio.gatling.javaapi.utils.Jwt;
import org.galaxio.gatling.utils.jwt.JwtGeneratorBuilder;
import scala.jdk.javaapi.CollectionConverters;

import java.time.Duration;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;
import static org.galaxio.gatling.javaapi.FakerApi.*;
import static org.galaxio.gatling.javaapi.Feeders.GeneratedFeeder;
import static org.galaxio.gatling.javaapi.SimulationConfig.baseUrl;
import static org.galaxio.gatling.javaapi.TemplateSyntax.*;

public class CheckoutSimulation extends SimulationWithTransactions {
    private static final JwtGeneratorBuilder JWT_GEN = Jwt.jwt("HS256", "tutorial-secret")
        .defaultHeader()
        .claims(Jwt.claims()
            .issuer("checkout-perf")
            .subject("#{userId}")
            .expiresIn(Duration.ofMinutes(5))
            .issuedAtNow());

    {
        List<Assertion> nfr = OpenNfrAssertions.fromYaml("src/test/resources/checkout-nfr.yaml");
        HttpProtocolBuilder httpProtocol = http.baseUrl(baseUrl());

        Iterator<Map<String, Object>> ordersFeeder = GeneratedFeeder(
            field("userId", uuidString()),
            field("sku", sku())
        );

        String orderBody = makeJson(
            sessionVar("userId", "userId"),
            sessionVar("sku", "sku"),
            field("quantity", 1)
        );

        ScenarioBuilder scn = scenario("Checkout Flow")
            .feed(ordersFeeder)
            .exec(Jwt.setJwtAsBearer(JWT_GEN))
            .exec(Transactions.startTransaction("checkout-e2e"))
            .exec(
                http("create-order")
                    .post("/orders")
                    .header("Authorization", "#{Authorization}")
                    .body(StringBody(orderBody))
                    .asJson()
                    .check(status().is(200))
            )
            .pause(1)
            .exec(
                http("get-order-status")
                    .get("/orders/latest")
                    .header("Authorization", "#{Authorization}")
                    .check(status().is(200))
            )
            .exec(Transactions.endTransaction("checkout-e2e"));

        setUp(
            scn.injectOpen(atOnceUsers(5))
                .protocols(httpProtocol)
        ).assertions(
            CollectionConverters.asScala(
                nfr.stream().map(Assertion::asScala).toList()
            ).toSeq()
        );
    }
}
```

**Kotlin (`src/gatling/kotlin/perf/CheckoutSimulation.kt`):**

```kotlin
package perf

import io.gatling.javaapi.core.CoreDsl.*
import io.gatling.javaapi.http.HttpDsl.http
import io.gatling.javaapi.http.HttpDsl.status
import org.galaxio.gatling.javaapi.FakerApi.*
import org.galaxio.gatling.javaapi.Feeders.GeneratedFeeder
import org.galaxio.gatling.javaapi.OpenNfrAssertions
import org.galaxio.gatling.javaapi.SimulationConfig.baseUrl
import org.galaxio.gatling.javaapi.SimulationWithTransactions
import org.galaxio.gatling.javaapi.TemplateSyntax.*
import org.galaxio.gatling.javaapi.Transactions
import org.galaxio.gatling.javaapi.utils.Jwt.*
import scala.jdk.javaapi.CollectionConverters
import java.time.Duration

class CheckoutSimulation : SimulationWithTransactions() {
    private val jwtGen = jwt("HS256", "tutorial-secret")
        .defaultHeader()
        .claims(
            claims()
                .issuer("checkout-perf")
                .subject("#{userId}")
                .expiresIn(Duration.ofMinutes(5))
                .issuedAtNow(),
        )

    init {
        val nfr = OpenNfrAssertions.fromYaml("src/gatling/resources/checkout-nfr.yaml")
        val httpProtocol = http.baseUrl(baseUrl())

        val ordersFeeder = GeneratedFeeder(
            field("userId", uuidString()),
            field("sku", sku()),
        )

        val orderBody = makeJson(
            sessionVar("userId", "userId"),
            sessionVar("sku", "sku"),
            field("quantity", 1),
        )

        val scn = scenario("Checkout Flow")
            .feed(ordersFeeder)
            .exec(setJwtAsBearer(jwtGen))
            .exec(Transactions.startTransaction("checkout-e2e"))
            .exec(
                http("create-order")
                    .post("/orders")
                    .header("Authorization", "#{Authorization}")
                    .body(StringBody(orderBody))
                    .asJson()
                    .check(status().shouldBe(200)),
            )
            .pause(1)
            .exec(
                http("get-order-status")
                    .get("/orders/latest")
                    .header("Authorization", "#{Authorization}")
                    .check(status().shouldBe(200)),
            )
            .exec(Transactions.endTransaction("checkout-e2e"))

        setUp(
            scn.injectOpen(atOnceUsers(5))
                .protocols(httpProtocol),
        ).assertions(CollectionConverters.asScala(nfr.map { it.asScala() }).toSeq())
    }
}
```

## Step 3: Run and Inspect the Report

Run the simulation:

```bash
sbt 'Gatling/testOnly perf.CheckoutSimulation'
```

In the Gatling summary output, you will see:

- `create-order` and `get-order-status` request statistics.
- `checkout-e2e` transaction timing covering both requests **plus** the 1-second pause.
- Pass/fail results for each requirement defined in `checkout-nfr.yaml`.
