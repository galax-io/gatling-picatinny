# OpenNFR assertions

`OpenNfrAssertions` reads an [OpenNFR](https://github.com/galax-io/opennfr)
`RequirementSet` YAML file (`apiVersion: opennfr.io/v1`) and compiles its
criteria and guards into Gatling assertions.

<!-- prettier-ignore -->
> [!NOTE]
> This is an experimental feature currently under active development. It tracks
> upstream OpenNFR `v0.8.0`. Because OpenNFR is pre-1.0 and its schema changes
> between releases, this API sits outside Gatling Picatinny's binary
> compatibility guarantee. The deprecated `assertionFromYaml` path in
> [Assertions](assertions.md) remains untouched.

## Load an OpenNFR document

Call `OpenNfrAssertions.fromYaml(path)` inside your `Simulation` and pass the
returned assertions to `setUp(...).assertions(...)`.

Scala:

```scala
import io.gatling.core.Predef._
import org.galaxio.gatling.assertions.opennfr.OpenNfrAssertions

val nfr = OpenNfrAssertions.fromYaml("src/test/resources/opennfr-e2e.yaml").toSeq

setUp(scn.inject(atOnceUsers(10)))
  .assertions(nfr: _*)
```

Java:

```java
import org.galaxio.gatling.javaapi.OpenNfrAssertions;

setUp(scn.injectOpen(atOnceUsers(10)))
    .assertions(OpenNfrAssertions.fromYaml("src/test/resources/opennfr-e2e.yaml"));
```

Kotlin:

```kotlin
import org.galaxio.gatling.javaapi.OpenNfrAssertions

setUp(scn.injectOpen(atOnceUsers(10)))
  .assertions(OpenNfrAssertions.fromYaml("src/test/resources/opennfr-e2e.yaml"))
```

A refusal is total and loud: if any predicate in the document cannot be
rendered into a Gatling assertion, `OpenNfrAssertions.fromYaml` throws
`OpenNfrException` listing every reason across the entire file and emits zero
assertions.

## Worked OpenNFR example

Every document uses `apiVersion: opennfr.io/v1` and `kind: RequirementSet`.

```yaml
apiVersion: opennfr.io/v1
kind: RequirementSet
metadata:
  name: my-service

spec:
  requirements:
    - name: whole-run
      selector: {}
      criteria:
        - {displayName: 99th percentile, metric: loadtest.request.duration, aggregation: p99, op: lt, threshold: 1500, unit: ms}
        - {displayName: Error rate, bad: {error.type: "*"}, aggregation: rate, op: lt, threshold: 5, unit: "%"}
      guards:
        - {displayName: At least one request, aggregation: count, op: gte, threshold: 1, unit: "{request}"}

    - name: checkout
      selector:
        loadtest.group.name: [Checkout]
        loadtest.request.name: POST /checkout
      criteria:
        - {metric: loadtest.request.duration, aggregation: p95, op: lt, threshold: 500, unit: ms}
```

## Supported selectors, metrics, and operators

Gatling Picatinny implements the OpenNFR `v0.8.0` reach rules directly.

### Selectors

Selectors map to Gatling's `global`, `forAll`, or `details(...)` assertion
paths.

| Selector | Gatling target | Notes |
|---|---|---|
| `{}` | `global` | Applies across all requests |
| `{loadtest.request.name: "*"}` | `forAll` | Quantifies over every recorded request |
| `{loadtest.request.name: "POST /login"}` | `details("POST /login")` | Root-anchored request without enclosing group |
| `{loadtest.group.name: ["A", "B"], loadtest.request.name: "C"}` | `details("A" / "B" / "C")` | Request inside nested groups |
| `{loadtest.group.name: ["myGroup"]}` | `details("myGroup")` | Group scope; admits only `loadtest.group.duration` |

### Metrics, aggregations, and units

Only predicates that map to Gatling's response-time and request-count buffers
are admitted.

| Predicate shape | Supported `aggregation` | Supported `unit` |
|---|---|---|
| `metric: loadtest.request.duration` | `p<N>` (for example `p99`), `max`, `min`, `avg`, `stddev` | `ms`, `s` (converted exact decimal to whole ms) |
| `metric: loadtest.group.duration` | `p<N>`, `max`, `min`, `avg`, `stddev` | `ms`, `s` (group-only selector required) |
| `bad: {error.type: "*"}` | `rate`, `count` | `%`, `1` for `rate`; `{request}` for `count` |
| No `metric`, no `bad`, no `good` | `count`, `rate` | `{request}` for `count`; `{request}/s` for `rate` |

Supported comparison operators (`op`) are `lt`, `lte`, `gt`, `gte`, and `eq`.
Unsupported operators (such as `neq`), `sum`, `good`, filtered `bad` numerators,
non-whole millisecond thresholds, and units outside the table above fail
validation with an explicit reason.

## Migrate from NFR-YAML to OpenNFR

When moving from `assertionFromYaml` (see [Assertions](assertions.md)) to
`OpenNfrAssertions.fromYaml`, map keys and scopes as follows.

### Metric keys

The legacy builder's implicit operator is always `lt` (`op: lt`). Store the
original Russian label in `displayName` if you want to preserve it.

| NFR-YAML key | OpenNFR predicate |
|---|---|
| `99 перцентиль времени выполнения` | `{metric: loadtest.request.duration, aggregation: p99, op: lt, unit: ms}` |
| `95 перцентиль времени выполнения` | `{metric: loadtest.request.duration, aggregation: p95, op: lt, unit: ms}` |
| `75 перцентиль времени выполнения` | `{metric: loadtest.request.duration, aggregation: p75, op: lt, unit: ms}` |
| `50 перцентиль времени выполнения` | `{metric: loadtest.request.duration, aggregation: p50, op: lt, unit: ms}` |
| `Максимальное время выполнения` | `{metric: loadtest.request.duration, aggregation: max, op: lt, unit: ms}` |
| `Процент ошибок` | `{bad: {error.type: "*"}, aggregation: rate, op: lt, unit: "%"}` |

### Scopes and `loadtest.group.duration`

Group-only NFR-YAML targets (such as `myGroup: '1600'`) map to
`loadtest.group.duration` under a group-only selector in OpenNFR `v0.8.0`:

```yaml
- name: mygroup-itself
  selector:
    loadtest.group.name: [myGroup]
  criteria:
    - {metric: loadtest.group.duration, aggregation: p95, op: lt, threshold: 1600, unit: ms}
```

<!-- prettier-ignore -->
> [!IMPORTANT]
> `loadtest.group.duration` maps to Gatling's `groupCumulatedResponseTime`,
> which is the sum of operation durations inside the group and excludes pauses.
> Setting `gatling.charting.useGroupDurationMetric` changes report charts only
> and does not affect assertions. Do not put a group name under
> `loadtest.request.name` as a workaround.

### Retired `http.client.request.duration` metric

OpenNFR `v0.8.0` retired `http.client.request.duration` without an alias.
Documents using it are refused with an error pointing to
`loadtest.request.duration` (for individual operations) or
`loadtest.group.duration` (for group-only selectors).

### Quantified guards

A requirement's `selector` applies to both `criteria` and `guards`. Under
`{loadtest.request.name: "*"}`, a guard compiles to `forAll()`, which expands to
zero assertions on an empty run and passes vacuously. Place run-existence guards
(such as `count >= 1`) on a `{}` global requirement instead.

## Known upstream disagreements

Gatling Picatinny follows OpenNFR's published `v0.8.0` reach tables verbatim
and notes two upstream disagreements in refusal messages when triggered:

| Shape | Upstream reference |
|---|---|
| `count` or `rate` over a duration metric | Reported from Gatling Picatinny; Gatling computes both from the same buffer as percentiles, but the published row refuses them |
| Units `ns`, `us`, `min`, `h` | [`opennfr#74`](https://github.com/galax-io/opennfr/issues/74) — Gatling `responseTime` supports them, while the published unit table excludes them |

## Next steps

Explore a complete simulation or compare with the deprecated assertions API:

- See a runnable end-to-end OpenNFR simulation in
  [`OpenNfrAssertionsE2E.scala`](../examples/scala-sbt-example/src/test/scala/org/galaxio/performance/picatinny/OpenNfrAssertionsE2E.scala).
- Compare with the deprecated NFR-YAML path in [Assertions](assertions.md).
