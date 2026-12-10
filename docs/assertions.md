# Assertions

`AssertionsBuilder` (Scala) and `Assertions` (Java and Kotlin) load
non-functional requirement (NFR) latency and error-rate assertions from a YAML
file using `assertionFromYaml`.

<!-- prettier-ignore -->
> [!WARNING]
> `assertionFromYaml` and `AssertionBuilderException` are deprecated since
> `v1.18.0` and will not be removed before major version `2.0.0`. For new
> projects, evaluate [OpenNFR assertions](opennfr.md). See
> [Migration guide](migration.md#deprecations) for deprecation status.

## Import `assertionFromYaml`

Import the assertion builder for your simulation language.

Scala:

```scala
import org.galaxio.gatling.assertions.AssertionsBuilder.assertionFromYaml
```

Java:

```java
import static org.galaxio.gatling.javaapi.Assertions.assertionFromYaml;
```

Kotlin:

```kotlin
import org.galaxio.gatling.javaapi.Assertions.assertionFromYaml
```

## Supported requirements and YAML format

The YAML loader reads a top-level `nfr` list where each entry specifies a
Russian `key` and a `value` map of target paths (`all` for global, or
`Group / Request` segments separated by `" / "`) to string thresholds.

| Requirement | YAML key | Threshold type |
|---|---|---|
| 99th percentile response time (ms) | `99 перцентиль времени выполнения` | Integer |
| 95th percentile response time (ms) | `95 перцентиль времени выполнения` | Integer |
| 75th percentile response time (ms) | `75 перцентиль времени выполнения` | Integer |
| 50th percentile response time (ms) | `50 перцентиль времени выполнения` | Integer |
| Maximum response time (ms) | `Максимальное время выполнения` | Integer |
| Failed requests percentage | `Процент ошибок` | Decimal (`Double`) |

Create an NFR YAML file such as `src/test/resources/nfr.yml`:

```yaml
nfr:
  - key: '99 перцентиль времени выполнения'
    value:
      GET /: '500'
      MyGroup / MyRequest: '900'
      request_1: '700'
      all: '1000'
  - key: 'Процент ошибок'
    value:
      all: '5'
  - key: 'Максимальное время выполнения'
    value:
      GET /: '1000'
      all: '2000'
```

Unrecognized `key` entries log a warning and are skipped. Non-numeric thresholds
fail fast with `IllegalArgumentException` in Scala or `AssertionBuilderException`
in Java and Kotlin.

## Pass assertions to `setUp`

Pass the result of `assertionFromYaml` directly to Gatling's `.assertions(...)`
method.

Scala:

```scala
import io.gatling.core.Predef._
import org.galaxio.gatling.assertions.AssertionsBuilder.assertionFromYaml

class NfrSimulation extends Simulation {
  setUp(
    scn.inject(atOnceUsers(10)).protocols(httpProtocol),
  ).maxDuration(10)
    .assertions(assertionFromYaml("src/test/resources/nfr.yml"))
}
```

Java:

```java
import static io.gatling.javaapi.core.CoreDsl.atOnceUsers;
import static org.galaxio.gatling.javaapi.Assertions.assertionFromYaml;

import io.gatling.javaapi.core.Simulation;

public class NfrSimulation extends Simulation {
  public NfrSimulation() {
    setUp(
      scn.injectOpen(atOnceUsers(10)).protocols(httpProtocol)
    ).maxDuration(10)
     .assertions(assertionFromYaml("src/test/resources/nfr.yml"));
  }
}
```

Kotlin:

```kotlin
import io.gatling.javaapi.core.CoreDsl.atOnceUsers
import io.gatling.javaapi.core.Simulation
import org.galaxio.gatling.javaapi.Assertions.assertionFromYaml

class NfrSimulation : Simulation() {
  init {
    setUp(
      scn.injectOpen(atOnceUsers(10)).protocols(httpProtocol),
    ).maxDuration(10)
      .assertions(assertionFromYaml("src/test/resources/nfr.yml"))
  }
}
```

## Next steps

Continue with the replacement assertions API or check the deprecation policy:

- Migrate to tool-agnostic requirement sets in [OpenNFR assertions](opennfr.md).
- Review the project deprecation schedule in
  [Migration guide](migration.md#deprecations).
