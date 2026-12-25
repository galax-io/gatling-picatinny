# gatling-picatinny — Agent Guide

Gatling DSL extension library: config, feeders, transactions, assertions, JWT, Redis, diagnostics, profiles and shared utilities, with a Java/Kotlin facade. A published library, `org.galaxio:gatling-picatinny_2.13`: its public Scala and Java APIs, DSL behaviour and serialized config and profile formats are compatibility-sensitive.

## Role

Principal Engineer: Scala, Gatling DSL and Java/Kotlin facade design, HTTP and Redis, load testing. The principles of this repository are in `.specify/memory/constitution.md`.

## Stack

Scala 2.13.18 on sbt 2.0.9, Java 17 (compile target; CI: Temurin 17 and 21), Gatling 3.13.5 (`Provided`). PureConfig, Circe, json4s, Jackson, Scala Logging, Generex, jwt-scala, fast-uuid; ScalaTest, ScalaMock, ScalaCheck, JUnit 5 (sbt-jupiter-interface), Testcontainers, JMH, scalafix, `-Werror` with `-Xlint`.

## Commands

`.sbtopts` sets `--server`: without it sbt 2's thin client joins several commands into one line and can run zero tests. Use `testOnly`, never `test`: on sbt 2 `test` is `testQuick` and reports success having run zero tests.

```bash
# hooks         scripts/install-hooks.sh once per clone (brew install lefthook sbt ktlint shfmt ruff); the hook runs lefthook.yml and then the unit tests, CI checks the same
# install       sbt update Test/compile scalafmtCheckAll scalafmtSbtCheck "scalafixAll --check" mimaReportBinaryIssues coverage update coverageOff
# test          sbt compile "Test/testOnly"
# integration   sbt integration/testOnly
# benchmarks    sbt Jmh/run
# release-check sbt clean coverage "Test/testOnly" "integration/testOnly" coverageOff coverageReport coverageAggregate
# release-check scripts/test-sbt-upgrade-parity-scope.sh
```

A change is done when the tests above pass and the jobs of `lefthook.yml`, the formatters and linters, find nothing; run them by hand where the hook does not run. The `# release-check` lines are what the release checks besides: run one when the change touches what it checks.

## Structure

`src/main/scala/org/galaxio/gatling/` -> `config/` simulation config loading, masking, defaults and typed params; `feeders/` random, faker, HTTP, CSV and Vault feeders and feeder syntax; `transactions/` protocol, actors, trackers, actions and builders; `templates/`, `utils/jwt/`, `assertions/`, `profile/` templating, JWT generation, NFR and assertion builders, profile DSL and runtime; `redis/`, `storage/`, `diagnostics/`, `utils/` Redis actions, session storage, startup diagnostics and cross-cutting utilities; `src/main/java/org/galaxio/gatling/javaapi/` -> the thin Java/Kotlin facade; `integration/` -> Testcontainers tests, never published; `examples/` -> consumer projects (Scala sbt, Java Maven, Kotlin Gradle).

## Architecture

The Scala DSL and runtime are the source of truth; the Java/Kotlin facade stays thin and delegates. A facade that reimplements core logic is wrong.

Review runtime-sensitive behaviour carefully: transaction boundaries, feeder determinism, JWT generation, Redis side effects, startup diagnostics, masking, profile expansion.

## Idiomatic Scala

`Try`, `Option`, `Either`, pattern matching, `flatMap` and `collect`. No `try/catch` for control flow, no `== null`, no `indexOf`/`substring`, no double conversions.

## Test Model

The test strategy is the constitution's Principle III, and `TESTING.md` is its authority: the layers, the gates and their escape hatches. This is how each layer runs; a change takes the layers that fit it.

| Layer | What it covers | Run |
|---|---|---|
| unit / functional | pure functions and HTTP-emitting code with ScalaMock at the edges | `sbt "Test/testOnly"` |
| DSL / action component | actions, trackers, transactions and builders on the `transactions/Mocks` harness | `sbt "Test/testOnly"` |
| external integration | Redis, Vault and JDBC in containers (needs Docker), JWT and diagnostics, in `integration/` | `sbt integration/testOnly` |
| end-to-end | a real `Simulation` against WireMock in the projects under `examples/`, on a locally published artifact; WireMock stays in the examples | the example's own Gatling task (`sbt 'Gatling/testOnly *'`, `mvn gatling:test`, `gradle gatlingRun`); `scripts/test-scala-sbt-template.sh` and `scripts/test-kotlin-gradle-template.sh` |
| compile guard | public DSL signatures | `sbt "Test/testOnly"` |
| facade delegation | JUnit 5: facade output equals Scala output | `sbt "Test/testOnly"` |
| shell | hermetic bash suites of the scripts and git hooks | `bash <suite>` for each `scripts/*_test.sh` and `.githooks/*_test.sh` |

The coverage floor is 75 percent statement and 66 percent branch (`build.sbt`; the ratchet is in `TESTING.md`).

## Boundaries

**Always:** preserve backward compat for published public APIs and any downstream consumers, the example projects among them. `build.sbt` + `project/` = dependency truth, `project/build.properties` = the single sbt pin, `.github/workflows/` = CI/release truth. Prefer small, clear, backward-compatible changes unless the task requires otherwise.

**Ask first**, when the task or its spec does not already say so: a new or upgraded dependency, a breaking change of a published API or a serialized format, a change of how a release is built or published, a licence change; here also a change of a public Scala or Java signature, of DSL behaviour, of a default or of a config or profile format. Others depend on these, and a published version cannot be taken back. With no one to answer, leave that part undone and say so in the answer.

**Never:** mock the Gatling runtime where a real integration path exists; write explanatory comments inside function, method, or test bodies (comments are strictly for package/declaration documentation and mandatory tool directives); when changing code that holds such a comment, remove it and rework the code it excuses.

## Release

The maintainer releases from `galax-io/galaxio-sdlc-backlog` with `scripts/release.sh gatling-picatinny [vX.Y.Z]`; a patch is tagged on `release/X.Y.0` after a cherry-pick. This repository has no `release-build.yml`, so `scripts/release-build.sh`, the release of a business milestone, does not release it.

What a release publishes: the library on Maven Central and a GitHub Release, by `release.yml` on the tag `vX.Y.Z`, which runs `sbt compile "Test/testOnly"` and a Trivy vulnerability gate first and keeps an SBOM; its notes come from git-cliff (`cliff.toml`). Merging to `main` publishes nothing.

- The version comes from the tag (dynver).
- Tags only on `main` or `release/*`: `release.yml` rejects any other.
- Never delete a release tag once publishing has started (the registry deployment sticks), and never reuse a version number (Sonatype Central rejects it for good).
- Before tagging, review the outstanding MiMa warnings (`sbt mimaReportBinaryIssues || true`; `mimaFindBinaryIssues` prints nothing and looks clean when it is not): each is fixed, or acknowledged by a justified `mimaBinaryIssueFilters` entry with the version bump the constitution asks for.
- Before tagging, run the dependency-hygiene report and triage its findings; it only reports (`TESTING.md`, "Static analysis & gates").
- After releasing, move `mimaPreviousArtifacts` in `build.sbt` to the published version.
