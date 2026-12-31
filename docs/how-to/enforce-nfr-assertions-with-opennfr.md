# Enforce Non-Functional Requirements with OpenNFR

Use this guide when you want to define latency, error-rate, and throughput assertions in a tool-agnostic OpenNFR `v0.19.0` YAML file (`RequirementSet`) and enforce them in a Gatling simulation.

## Write an OpenNFR `RequirementSet` YAML File

1. Create `src/test/resources/nfr.yaml` using `apiVersion: opennfr.io/v1`, `kind: RequirementSet`, `loadtest.request.duration` for request latencies, and `loadtest.group.cumulated_duration` for group-level latencies (the sum of the group's requests, pauses excluded):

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
        - {metric: loadtest.group.cumulated_duration, aggregation: p95, op: lt, threshold: 1600, unit: ms}
```

> **Put run-existence guards on `{}` (global) rather than `{loadtest.request.name: "*"}`:** A `forAll` selector expands to zero assertions if zero requests were recorded and passes vacuously.

## Load and Attach Assertions to Your Simulation

Call `OpenNfrAssertions.fromYaml(...)` before starting any local mock servers or test resources so an invalid YAML document fails immediately without leaking resources.

**Scala:**

```scala
import io.gatling.core.Predef._
import org.galaxio.gatling.assertions.opennfr.OpenNfrAssertions

class MySimulation extends Simulation {
  private val nfr = OpenNfrAssertions.fromYaml("src/test/resources/nfr.yaml").toSeq

  setUp(scn.inject(atOnceUsers(10)))
    .protocols(httpProtocol)
    .assertions(nfr: _*)
}
```

**Java:**

```java
import io.gatling.javaapi.core.Assertion;
import io.gatling.javaapi.core.Simulation;
import org.galaxio.gatling.javaapi.OpenNfrAssertions;
import java.util.List;
import static io.gatling.javaapi.core.CoreDsl.*;

public class MySimulation extends Simulation {
  {
    List<Assertion> nfr = OpenNfrAssertions.fromYaml("src/test/resources/nfr.yaml");

    setUp(scn.injectOpen(atOnceUsers(10)))
        .protocols(httpProtocol)
        .assertions(nfr);
  }
}
```

**Kotlin:**

```kotlin
import io.gatling.javaapi.core.CoreDsl.atOnceUsers
import io.gatling.javaapi.core.Simulation
import org.galaxio.gatling.javaapi.OpenNfrAssertions

class MySimulation : Simulation() {
  init {
    val nfr = OpenNfrAssertions.fromYaml("src/test/resources/nfr.yaml")

    setUp(scn.injectOpen(atOnceUsers(10)))
      .protocols(httpProtocol)
      .assertions(nfr)
  }
}
```

If any predicate in the file is unsupported or malformed, `OpenNfrAssertions.fromYaml` throws `OpenNfrException` listing every reason at once and emits no partial assertions. See the [Transactions and Assertions Reference](../reference/transactions-and-assertions.md) for all supported selectors, aggregations, units, and refused shapes.

> **A key the renderer does not read is ignored, without an error.** This includes `spec.guards`, added in OpenNFR `v0.20.0`: a condition written there is not checked, and the run can pass. It also includes a misspelled key such as `gaurds`. Write a condition of the whole run as `guards` of a requirement with `selector: {}`, as in the example above.
