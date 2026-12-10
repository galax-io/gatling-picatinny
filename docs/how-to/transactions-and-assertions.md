# How to Measure Transactions and Enforce YAML Assertions

Use this guide when you need pause-inclusive latency tracking across a sequence of scenario steps (`SimulationWithTransactions`) or want to load Gatling assertions from an external YAML file using OpenNFR (`OpenNfrAssertions`) or the legacy NFR-YAML format (`assertionFromYaml`).

For the full OpenNFR `v0.8.0` reachability matrix and legacy NFR-YAML key list, see the [Assertions & OpenNFR Reference](../reference/assertions-and-opennfr.md).

## Track pause-inclusive transactions

Unlike Gatling's built-in `group(...)` (which excludes `pause` durations unless configured otherwise), a Picatinny transaction measures the elapsed time from `startTransaction(name)` to `endTransaction(name)` **including** pauses.

Your simulation class **must** extend `SimulationWithTransactions` instead of Gatling's `Simulation`:

### Scala

```scala
import io.gatling.core.Predef._
import org.galaxio.gatling.transactions.Predef._

class CheckoutSimulation extends SimulationWithTransactions {
  val scn = scenario("Checkout")
    .startTransaction("checkout")
    .exec(Actions.addToCart())
    .pause(2)
    .exec(Actions.pay())
    .endTransaction("checkout")

  setUp(scn.inject(atOnceUsers(10))).protocols(httpProtocol)
}
```

### Java

```java
import org.galaxio.gatling.javaapi.SimulationWithTransactions;
import static io.gatling.javaapi.core.CoreDsl.*;
import static org.galaxio.gatling.javaapi.Transactions.*;

public final class CheckoutSimulation extends SimulationWithTransactions {
    {
        var scn = scenario("Checkout")
            .exec(startTransaction("checkout"))
            .exec(Actions.addToCart())
            .pause(2)
            .exec(Actions.pay())
            .exec(endTransaction("checkout"));

        setUp(scn.injectOpen(atOnceUsers(10))).protocols(httpProtocol);
    }
}
```

### Kotlin

```kotlin
import io.gatling.javaapi.core.CoreDsl.*
import org.galaxio.gatling.javaapi.SimulationWithTransactions
import org.galaxio.gatling.javaapi.Transactions.*

class CheckoutSimulation : SimulationWithTransactions() {
    init {
        val scn = scenario("Checkout")
            .exec(startTransaction("checkout"))
            .exec(Actions.addToCart())
            .pause(2)
            .exec(Actions.pay())
            .exec(endTransaction("checkout"))

        setUp(scn.injectOpen(atOnceUsers(10))).protocols(httpProtocol)
    }
}
```

- Pass an explicit epoch-millisecond stop time with `endTransaction("checkout", stopTimeMillis)` when needed.
- Override the in-flight event queue bound (default `100000`) via `simulation.conf` or `-Dgalaxio.transactions.maxInFlight=<int>`.

## Enforce OpenNFR `v0.8.0` assertions (Experimental)

`OpenNfrAssertions.fromYaml` parses an [OpenNFR](https://github.com/galax-io/opennfr) `RequirementSet` (`apiVersion: opennfr.io/v1`, `kind: RequirementSet`, tracking upstream **`v0.8.0`**) and turns every criterion and guard into Gatling assertions. If **any** predicate in the document is unrenderable, the whole load fails with `OpenNfrException` listing every reason.

> **Experimental surface:** OpenNFR is pre-1.0, so `OpenNfrAssertions` is outside Picatinny's binary-compatibility guarantee.

### Step 1: Write `nfr.yaml`

Use `loadtest.request.duration` for individual requests (or global duration) and `loadtest.group.duration` when selecting only a group hierarchy. Do **not** use `http.client.request.duration` (retired in OpenNFR `v0.8.0` and refused by Picatinny).

```yaml
apiVersion: opennfr.io/v1
kind: RequirementSet
metadata:
  name: my-service

spec:
  requirements:
    - name: whole-run
      selector: {}
      guards:
        - {displayName: at least one request, aggregation: count, op: gte, threshold: 1, unit: "{request}"}
      criteria:
        - {displayName: 99th percentile, metric: loadtest.request.duration, aggregation: p99, op: lt, threshold: 1500, unit: ms}
        - {displayName: error rate, bad: {error.type: "*"}, aggregation: rate, op: lt, threshold: 5, unit: "%"}

    - name: checkout-request
      selector:
        loadtest.group.name: [Checkout]
        loadtest.request.name: POST /checkout
      criteria:
        - {metric: loadtest.request.duration, aggregation: p95, op: lt, threshold: 500, unit: ms}

    - name: checkout-group
      selector:
        loadtest.group.name: [Checkout]
      criteria:
        - {metric: loadtest.group.duration, aggregation: p95, op: lt, threshold: 1600, unit: ms}
```

> **Important:** Always place a "run happened" guard (e.g., `aggregation: count, op: gte, threshold: 1`) on `selector: {}` (global), **not** on `{loadtest.request.name: "*"}`. Under `"*"`, Gatling `forAll()` evaluates zero assertions on an empty run and passes vacuously.

### Step 2: Load the assertions in your simulation

### Scala

```scala
import io.gatling.core.Predef._
import org.galaxio.gatling.assertions.opennfr.OpenNfrAssertions

// Build assertions before starting external servers (e.g. WireMock) so failures don't leak ports
private val nfr = OpenNfrAssertions.fromYaml("src/test/resources/nfr.yaml").toSeq

setUp(scn.inject(atOnceUsers(10)))
  .protocols(httpProtocol)
  .assertions(nfr: _*)
```

### Java

```java
import org.galaxio.gatling.javaapi.OpenNfrAssertions;
import static io.gatling.javaapi.core.CoreDsl.atOnceUsers;

setUp(scn.injectOpen(atOnceUsers(10)))
    .protocols(httpProtocol)
    .assertions(OpenNfrAssertions.fromYaml("src/test/resources/nfr.yaml"));
```

### Kotlin

```kotlin
import io.gatling.javaapi.core.CoreDsl.atOnceUsers
import org.galaxio.gatling.javaapi.OpenNfrAssertions

setUp(scn.injectOpen(atOnceUsers(10)))
    .protocols(httpProtocol)
    .assertions(OpenNfrAssertions.fromYaml("src/test/resources/nfr.yaml"))
```

## Load legacy NFR-YAML assertions (Deprecated)

> **Deprecated since `v1.18.0`:** `assertionFromYaml` and `AssertionBuilderException` are deprecated and slated for removal no earlier than `2.0.0+`. Migrate to `OpenNfrAssertions` where possible.

```scala
import org.galaxio.gatling.assertions.AssertionsBuilder.assertionFromYaml

setUp(scn.inject(atOnceUsers(10)))
  .protocols(httpProtocol)
  .assertions(assertionFromYaml("src/test/resources/nfr.yml"))
```

In Java/Kotlin, import `org.galaxio.gatling.javaapi.Assertions.assertionFromYaml`. See [Assertions & OpenNFR Reference](../reference/assertions-and-opennfr.md#legacy-nfr-yaml-assertions-deprecated) for the supported Russian YAML keys.
