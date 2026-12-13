# OpenNFR Translation and Reachability Semantics

Picatinny's experimental `OpenNfrAssertions` implements [OpenNFR](https://github.com/galax-io/opennfr) **`v0.8.0`** rather than wrapping or aliasing the deprecated NFR-YAML `assertionFromYaml` loader. Several strict behaviors exist by design to prevent silent test misconfiguration.

## Total and Loud Refusal

In the legacy NFR-YAML loader, an unrecognized key logged a warning and was skipped—so a file with ten requirements could silently run only nine checks. By contrast, `OpenNfrAssertions.fromYaml` decodes the YAML via circe's accumulating decoder (`decodeAccumulating`) and resolves every predicate against the OpenNFR reachability rules before emitting a single Gatling `Assertion`. If any field, selector, metric, unit, or operator cannot be rendered, `OpenNfrException` is thrown listing **every** error in the document, and zero assertions are returned.

## Retirement of `http.client.request.duration` and the Group Metric Split

OpenNFR `v0.8.0` retired `http.client.request.duration` because a single name conflated vantage point (client vs. server), protocol (`http`), and granularity (individual request vs. group), and overlapped with metrics emitted by non-load-test telemetry producers. Picatinny intentionally does **not** alias the retired name—documents containing it fail with a message pointing to its two replacements:

1. **`loadtest.request.duration`:** Maps to Gatling's `responseTime` statistic for global (`{}`), single-request, group+request, or `forAll` (`{loadtest.request.name: "*"}`) scopes.
2. **`loadtest.group.duration`:** Maps to Gatling's `groupCumulatedResponseTime` statistic and is admitted **only** under a group-only selector (`{loadtest.group.name: [...]}` without `loadtest.request.name`). Likewise, no other metric is admitted under a group-only selector.

### Why Group Assertions and Gatling Charts Can Disagree

Gatling's assertion API reads only `groupCumulatedResponseTime`—the **sum** of request durations inside a group, excluding `pause(...)` durations. Gatling's HTML report setting `gatling.charting.useGroupDurationMetric` (default `false`) switches report charts between cumulated time and wall-clock traversal time, but does not affect assertions. Even with that flag enabled in `gatling.conf`, OpenNFR `loadtest.group.duration` assertions still evaluate cumulated response time.

## Why Run-Existence Guards Belong on `{}`

An OpenNFR requirement shares one `selector` across both `criteria` and `guards`. Under `{loadtest.request.name: "*"}`, every predicate renders using Gatling's `forAll` scope. In Gatling, `forAll` quantifies over the recorded request stats; if zero requests were executed, `forAll` evaluates zero assertions and passes vacuously. Placing a minimum count or throughput guard on `selector: {}` (`global`) instead guarantees an empty run fails (`opennfr#69`).

## Exact Decimal Conversion and Upstream Reach Tables

`OpenNfrAssertions` parses `threshold` as `BigDecimal` rather than `Double`, so conversions such as `1.001 s` → `1001 ms` do not fail due to binary floating-point rounding (`opennfr#59`). Values that do not land on an exact whole number of milliseconds (for example `1.0005 s`) are refused rather than rounded, because rounding silently shifts the SLA bar.

Where Gatling could technically compute a shape that the published OpenNFR `v0.8.0` reach tables forbid (`count`/`rate` over a duration metric, or `ns`/`us`/`min`/`h` duration units per `opennfr#74`), Picatinny follows the published OpenNFR tables verbatim and attaches a note naming the upstream disagreement in the refusal message.
