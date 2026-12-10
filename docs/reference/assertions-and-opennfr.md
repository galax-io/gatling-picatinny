# Assertions & OpenNFR Reference

Complete reference for Picatinny's YAML assertion loaders: experimental **OpenNFR (`v0.8.0`)** and deprecated **NFR-YAML**.

---

## OpenNFR Assertions (Experimental)

- **Scala:** `org.galaxio.gatling.assertions.opennfr.{OpenNfrAssertions, OpenNfrException}` (`OpenNfrAssertions.fromYaml(path): Iterable[Assertion]`)
- **Java/Kotlin:** `org.galaxio.gatling.javaapi.OpenNfrAssertions` (`OpenNfrAssertions.fromYaml(path): List<Assertion>`)
- **Tracked upstream release:** OpenNFR **`v0.8.0`** (pre-1.0; outside Picatinny's binary-compatibility guarantee)
- **Failure contract:** Total-and-loud refusal. If the file cannot be read, fails schema decoding, fails envelope checks, or contains any unrenderable predicate, `fromYaml` produces **zero** assertions and throws `OpenNfrException` listing **all** reasons.

### Document envelope

```yaml
apiVersion: opennfr.io/v1
kind: RequirementSet
metadata:
  name: my-service
spec:
  requirements:
    - name: ...
      selector: ...
      criteria: [...]
      guards: [...] # optional
```

### Supported selectors

| Selector | Gatling scope | Notes |
|---|---|---|
| `{}` | `global` | All requests pooled |
| `{loadtest.request.name: "*"}` | `forAll` | Per-request scope (`forAll()` expands to 0 assertions on an empty run) |
| `{loadtest.request.name: "GET /x"}` | `details("GET /x")` | Root-anchored request (no enclosing group) |
| `{loadtest.group.name: ["G1", "G2"], loadtest.request.name: "R"}` | `details("G1" / "G2" / "R")` | Group hierarchy + request |
| `{loadtest.group.name: ["G1"]}` | `details("G1")` | Group-only scope; **must** be paired with `metric: loadtest.group.duration` |

Selectors with unknown keys, empty strings, empty `loadtest.group.name` arrays, or `"*"` inside a group path are refused.

### Supported metrics, aggregations, operators, and units

| Measure | Valid scopes | Supported `aggregation` | Supported `unit` | Gatling target |
|---|---|---|---|---|
| `metric: loadtest.request.duration` | Global, `forAll`, request `details` | `p<n>` (e.g. `p50`, `p95`, `p99`, `p99.9`), `max`, `min`, `avg`, `stddev` | `ms`, `s` (must convert to whole 32-bit `Int` ms; never rounded) | `responseTime` |
| `metric: loadtest.group.duration` | Group-only `details` (`loadtest.group.name` without `loadtest.request.name`) | `p<n>`, `max`, `min`, `avg`, `stddev` | `ms`, `s` (whole 32-bit `Int` ms) | `groupCumulatedResponseTime` (sum of enclosed operation durations; excludes pauses) |
| `bad: {error.type: "*"}` (no `metric`) | Global, `forAll`, request `details` | `rate` (`%`, `1`), `count` (`{request}` whole 64-bit `Long`) | `%`, `1`, `{request}` | `failedRequests.percent` / `failedRequests.count` |
| No `metric`, no `bad`, no `good` | Global, `forAll`, request `details` | `count` (`{request}` whole 64-bit `Long`), `rate` (`{request}/s`) | `{request}`, `{request}/s` | `allRequests.count` / `requestsPerSec` |

**Supported `op` values:** `lt`, `lte`, `gt`, `gte`, `eq` (mapped to Gatling `.is(...)`).

### Refused constructs & known upstream disagreements

- **Retired metric:** `http.client.request.duration` was retired in OpenNFR `v0.8.0` and is **refused** (not aliased); use `loadtest.request.duration` or `loadtest.group.duration`.
- **Refused operators/aggregations/shapes:** `neq`, `sum`, `good`, filtered `bad` other than `{error.type: "*"}`, mixing `metric` with `bad`/`good`, non-whole ms/count after unit conversion, and `http.client.*` or body-size metrics.
- **Known upstream disagreements (`Reach.localDecisions`):**
  1. `count` / `rate` over a duration metric: refused to match upstream reach tables (even though Gatling computes request counts from the same buffer).
  2. Duration units `ns`, `us`, `min`, `h` (`opennfr#74`): refused to match upstream's Units table (only `ms` and `s` are accepted).

---

## Legacy NFR-YAML Assertions (Deprecated)

> **Deprecated since `v1.18.0`:** `AssertionsBuilder.assertionFromYaml`, `javaapi.Assertions.assertionFromYaml`, and `javaapi.AssertionBuilderException` are slated for removal no earlier than `2.0.0+`.

- **Scala:** `org.galaxio.gatling.assertions.AssertionsBuilder.assertionFromYaml(path): Iterable[Assertion]`
- **Java/Kotlin:** `org.galaxio.gatling.javaapi.Assertions.assertionFromYaml(path): List<Assertion>`

### Supported YAML keys

| YAML `key` | Gatling assertion (always `.lt(...)`) | Value parsing |
|---|---|---|
| `99 перцентиль времени выполнения` | `responseTime.percentile(99).lt(ms)` | Whole `Int` ms |
| `95 перцентиль времени выполнения` | `responseTime.percentile(95).lt(ms)` | Whole `Int` ms |
| `75 перцентиль времени выполнения` | `responseTime.percentile(75).lt(ms)` | Whole `Int` ms |
| `50 перцентиль времени выполнения` | `responseTime.percentile(50).lt(ms)` | Whole `Int` ms |
| `Максимальное время выполнения` | `responseTime.max.lt(ms)` | Whole `Int` ms |
| `Процент ошибок` | `failedRequests.percent.lt(pct)` | `Double` percentage (fractional values accepted) |

- Target `"all"` resolves to `global`; any other target splits on `" / "` into `details(AssertionPathParts(...))`.
- Unrecognized keys emit a warning and are skipped.
