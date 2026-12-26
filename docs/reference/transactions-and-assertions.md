# Transactions and Assertions Reference

This reference documents Picatinny's transaction tracking DSL (`SimulationWithTransactions`), the experimental OpenNFR `v0.8.0` assertion renderer (`OpenNfrAssertions`), and the deprecated NFR-YAML loader (`assertionFromYaml`).

## Transactions

### Packages and Entry Points

| Language | Base simulation class | DSL methods |
|---|---|---|
| Scala | `org.galaxio.gatling.transactions.Predef.SimulationWithTransactions` | Import `org.galaxio.gatling.transactions.Predef._`; calls `.startTransaction(tName)` and `.endTransaction(tName [, stopTime])` on `ScenarioBuilder` |
| Java / Kotlin | `org.galaxio.gatling.javaapi.SimulationWithTransactions` | `Transactions.startTransaction(name)`, `Transactions.endTransaction(name)`, `Transactions.endTransaction(name, longTime)` returning `ChainBuilder` |

Simulations using transactions must extend `SimulationWithTransactions`, which automatically registers `TransactionsProtocol` when `setUp(...).protocols(...)` is invoked.

### Transaction Signatures and Configuration

| Member | Type / Default | Notes |
|---|---|---|
| `startTransaction(tName)` | `Expression[String]` (Scala) / `String` (Java/Kotlin) | Starts timing using Gatling's monotonic clock |
| `endTransaction(tName)` | `Expression[String]` (Scala) / `String` (Java/Kotlin) | Ends timing using Gatling's monotonic clock; measures elapsed time including pauses |
| `endTransaction(tName, stopTime)` | `Expression[String], Expression[Long]` / `String, Long` | Ends timing at explicit epoch millis `stopTime` |
| `galaxio.transactions.maxInFlight` | `Int`, default `100000` | Overridable via `simulation.conf` or `-Dgalaxio.transactions.maxInFlight=<n>`; bounds in-flight transaction events and reports dropped events under crash label `"transactions dropped"` |

## OpenNFR Assertions (Experimental)

Tracks upstream [OpenNFR](https://github.com/galax-io/opennfr) **`v0.8.0`**. Outside Picatinny's binary-compatibility guarantee because OpenNFR is pre-1.0.

### Entry Points

| Language | Method | Return type | Failure behavior |
|---|---|---|---|
| Scala | `org.galaxio.gatling.assertions.opennfr.OpenNfrAssertions.fromYaml(path: String)` | `Iterable[Assertion]` | Throws `OpenNfrException(path, reasons: List[String])` listing every decoding/rendering refusal; never partially emits assertions |
| Java / Kotlin | `org.galaxio.gatling.javaapi.OpenNfrAssertions.fromYaml(String path)` | `List<io.gatling.javaapi.core.Assertion>` | Throws `OpenNfrException` |

### Document Envelope (`RequirementSet`)

| Field | Required value / rule |
|---|---|
| `apiVersion` | `"opennfr.io/v1"` |
| `kind` | `"RequirementSet"` |
| `spec.requirements` | Non-empty list of requirements, each with `name`, `selector`, `criteria`, and optional `guards` |

`criteria` and `guards` render identically under the requirement's `selector`.

### Selectors

| Selector shape | Gatling scope | Allowed metric / measure |
|---|---|---|
| `{}` | `global` | `loadtest.request.duration`, `bad: {error.type: "*"}`, request `count` / `rate` |
| `{loadtest.request.name: "<req>"}` | `details("<req>")` | `loadtest.request.duration`, `bad: {error.type: "*"}`, request `count` / `rate` |
| `{loadtest.group.name: ["g1", ...], loadtest.request.name: "<req>"}` | `details("g1" / ... / "<req>")` | `loadtest.request.duration`, `bad: {error.type: "*"}`, request `count` / `rate` |
| `{loadtest.request.name: "*"}` | `forAll` | `loadtest.request.duration`, `bad: {error.type: "*"}`, request `count` / `rate` (cannot combine with `loadtest.group.name`) |
| `{loadtest.group.name: ["g1", ...]}` (no request name) | `details("g1" / ...)` | **Only** `loadtest.group.duration` (cumulated group response time, excluding pauses) |

### Supported Metrics, Aggregations, Units, and Operators

| Shape | Metric / Numerator | Aggregations | Units | Target |
|---|---|---|---|---|
| Request latency | `metric: loadtest.request.duration` | `p<N>` (e.g. `p50`, `p95`, `p99`, `p99.5`), `max`, `min`, `avg`, `stddev` | `ms`, `s` | `responseTime` (must resolve to exact whole 32-bit integer `ms`) |
| Group latency | `metric: loadtest.group.duration` | `p<N>`, `max`, `min`, `avg`, `stddev` | `ms`, `s` | `groupCumulatedResponseTime` (must resolve to exact whole 32-bit integer `ms`) |
| Failure share | `bad: {error.type: "*"}` | `rate` | `%` (`×1`), `1` (`×100`) | `failedRequests.percent` (`Double`) |
| Failure count | `bad: {error.type: "*"}` | `count` | `{request}` | `failedRequests.count` (whole 64-bit integer) |
| Total count | *(no `metric`/`bad`/`good`)* | `count` | `{request}` | `allRequests.count` (whole 64-bit integer) |
| Throughput | *(no `metric`/`bad`/`good`)* | `rate` | `{request}/s` | `requestsPerSec` (`Double`) |

Supported operators (`op`): `lt`, `lte`, `gt`, `gte`, `eq` (mapped to `.lt`, `.lte`, `.gt`, `.gte`, `.is`).

### Refused Shapes and Known Upstream Disagreements

- **Retired metric**: `http.client.request.duration` (retired in OpenNFR `v0.8.0`) is refused with a pointer to `loadtest.request.duration` / `loadtest.group.duration`.
- **Refused constructs**: `neq`, `sum`, `good`, `bad` unless equal to `{error.type: "*"}` (for example `{}` or `{error.type: "500"}` are refused), combining `metric` with `bad`/`good`, empty path parts, wildcards in `loadtest.group.name`, non-integer millisecond thresholds (for example `1.0005 s`).
- **Known upstream divergences**:
  - `count` and `rate` over a metric (`loadtest.request.duration` / `loadtest.group.duration`) are refused per upstream reach tables.
  - Duration units `ns`, `us`, `min`, `h` are refused per upstream Units table (`opennfr#74`).
  - `allRequests.count` and `failedRequests.count` accept whole 64-bit `Long` values here (upstream `v0.8.0` specifies `Int`).
  - The YAML decoder checks `apiVersion`, `kind`, `spec.requirements.nonEmpty`, and decoded field types; it does not enforce `metadata.name`, `minItems` on `criteria`/`guards`, the requirement `name` regex, or reject unknown fields.

## Legacy NFR-YAML Assertions (Deprecated since `1.18.0`)

`assertionFromYaml` and `AssertionBuilderException` are deprecated since `1.18.0` and slated for removal no earlier than `2.0.0+`.

| Language | Entry point | Exception |
|---|---|---|
| Scala | `org.galaxio.gatling.assertions.AssertionsBuilder.assertionFromYaml(path: String): Iterable[Assertion]` | `IllegalArgumentException` on non-numeric thresholds |
| Java / Kotlin | `org.galaxio.gatling.javaapi.Assertions.assertionFromYaml(String path): List<Assertion>` | `org.galaxio.gatling.javaapi.AssertionBuilderException` |

Supported YAML keys under `nfr:`:

| YAML `key` | Gatling assertion | Value type |
|---|---|---|
| `99 перцентиль времени выполнения` | `responseTime.percentile(99).lt(v)` | Integer ms |
| `95 перцентиль времени выполнения` | `responseTime.percentile(95).lt(v)` | Integer ms |
| `75 перцентиль времени выполнения` | `responseTime.percentile(75).lt(v)` | Integer ms |
| `50 перцентиль времени выполнения` | `responseTime.percentile(50).lt(v)` | Integer ms |
| `Максимальное время выполнения` | `responseTime.max.lt(v)` | Integer ms |
| `Процент ошибок` | `failedRequests.percent.lt(v)` | Decimal percentage |

Scope keys under `value:`: `"all"` maps to `global`; `"Group / Request"` splits on `" / "` and maps to `details(...)`. Unrecognized metric keys log a warning and are skipped.
