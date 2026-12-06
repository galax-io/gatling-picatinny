---
detected_at: 36822db
ecosystems: [scala, shell]
default: scala
stacks:
  scala:
    cwd: .
    runner: sbt (ScalaTest + JUnit Jupiter)
    single: null
    file: 'sbt -batch "Test/testOnly {file}"'
    suite: 'sbt -batch "Test/testOnly"'
    watch: null
    coverage: 'sbt -batch clean coverage "Test/testOnly" "integration/testOnly" coverageOff coverageReport coverageAggregate'
    mutation: null
    acceptance: 'sbt -batch integration/testOnly'
    property: ScalaCheck
    approval: null
    contract: null
    test_glob: "src/test/{scala,java}/**/*{Spec,Test}.{scala,java}"
    exemplar:
      unit: src/test/scala/org/galaxio/gatling/utils/IntensityConverterTest.scala
      acceptance: integration/src/test/scala/org/galaxio/gatling/redis/RedisIntegrationSpec.scala
    helpers:
      - src/test/scala/org/galaxio/gatling/transactions/Mocks.scala
      - src/test/scala/org/galaxio/gatling/transactions/fixtures.scala
      - src/test/scala/org/galaxio/gatling/testutil/LogCapture.scala
      - src/test/scala/org/galaxio/gatling/testutil/LocaleFixture.scala
      - src/test/java/org/galaxio/gatling/javaapi/JavaUtilsTest.java
  shell:
    cwd: .
    runner: bash
    single: null
    file: 'bash {file}'
    suite: 'bash scripts/check-speckit_test.sh && bash .githooks/post-checkout_test.sh && bash scripts/test-sbt-upgrade-parity-scope.sh'
    watch: null
    coverage: null
    mutation: null
    acceptance: null
    property: null
    approval: null
    contract: null
    test_glob: "{scripts,.githooks}/*_test.sh"
    exemplar:
      unit: scripts/check-speckit_test.sh
    helpers: []
verified: [file, suite, coverage, acceptance]
suite_baseline: green
suite_seconds: 59
---

# TDD Stack Profile

## Conventions to match

### Scala and Java (`src/test/`, `integration/src/test/`)

- Unit and component specs live under `src/test/scala/org/galaxio/gatling/` as `*Spec.scala` or `*Test.scala` using ScalaTest (`AnyWordSpec` / `AnyFlatSpec` + `Matchers`). Property-based specs mix in `ScalaCheckDrivenPropertyChecks` (`IntensityConverterTest.scala`). Leaf HTTP collaborators use plain ScalaMock (`org.scalamock.scalatest.MockFactory`), never Mockito.
- Java facade tests live under `src/test/java/org/galaxio/gatling/javaapi/` as `*Test.java` using JUnit Jupiter (`@Test`) and AssertJ (`assertThat`).
- DSL / action component tests reuse `Mocks` (`src/test/scala/org/galaxio/gatling/transactions/Mocks.scala`) and `fixtures` (`src/test/scala/org/galaxio/gatling/transactions/fixtures.scala`) for `CoreComponents`, `RecordingStatsEngine`, `TestClock`, `FakeEventLoop`, and `latchAction` instead of mocking Gatling's runtime.
- Log-asserting suites use `LogCapture` (`src/test/scala/org/galaxio/gatling/testutil/LogCapture.scala`), and locale-sensitive suites coordinate via `LocaleFixture` (`src/test/scala/org/galaxio/gatling/testutil/LocaleFixture.scala`) so parallel suite execution remains deterministic.
- Container-backed integration tests live in the `integration` subproject (`integration/src/test/scala/`) using `testcontainers-scala-scalatest` (`ForAllTestContainer`, `GenericContainer`), with `Test / parallelExecution := false`.
- Exemplars to imitate: `src/test/scala/org/galaxio/gatling/utils/IntensityConverterTest.scala` for unit/property tests, `src/test/java/org/galaxio/gatling/javaapi/JavaUtilsTest.java` for JUnit 5 facade delegation, and `integration/src/test/scala/org/galaxio/gatling/redis/RedisIntegrationSpec.scala` for Testcontainers integration.

### Shell (`scripts/`, `.githooks/`)

- Hermetic bash test scripts (`scripts/check-speckit_test.sh`, `.githooks/post-checkout_test.sh`, `scripts/test-sbt-upgrade-parity-scope.sh`) create temporary repositories under `mktemp -d` with `trap ... EXIT` cleanup and report `pass`/`fail` counts.
- Exemplar to imitate: `scripts/check-speckit_test.sh`.

## Notes and constraints

- **Why `single` is `null` (Scala):** `sbt -batch 'Test/testOnly <Suite> -- -z "<name>"'` ran the matching test when present (1 passed), but exited `0` silently (`Total number of tests run: 0`, `No tests were executed.`) on a nonexistent test name; additionally, JUnit Jupiter tests do not support ScalaTest's `-z` filter. The TDD loop must run whole suites via `file` (where `{file}` is a fully-qualified suite class or `*ClassName` glob, not a `.scala`/`.java` path — `sbt testOnly` also exits `0` when zero suite classes match).
- **Why `testOnly` instead of `test`:** `project/build.properties` pins `sbt.version=2.0.9`, where `test` aliases `testQuick` and can report `[success]` with zero tests executed off the disk cache. Always use `Test/testOnly` and `integration/testOnly`.
- **Full suite timing:** `sbt -batch "Test/testOnly"` ran 921 ScalaTest tests (53 suites) and 105 JUnit Jupiter tests (1026 total) in 59s wall time (43s sbt elapsed), green at `36822db`.
- **Integration and coverage require Docker:** `sbt -batch integration/testOnly` ran 44 tests across 4 Testcontainers suites (Redis, Vault, PostgreSQL, HTTP transport) in 46s wall time. Coverage (`sbt -batch clean coverage "Test/testOnly" "integration/testOnly" coverageOff coverageReport coverageAggregate`) measured `82.72%` statement / `77.14%` branch in 76s wall time (above the `75%` / `66%` floor enforced by `coverageFailOnMinimum`).
- **Missing capabilities:** No mutation testing plugin (such as Stryker4s or PIT) is configured (`mutation: null`); verify test strength with deliberate-mutant spot checks. `watch`, `approval`, and `contract` are `null` (not configured / not verified in batch mode).
- **Shell suite:** All 3 self-contained shell test scripts ran green (`check-speckit_test.sh`: 25 passed; `post-checkout_test.sh`: 16 passed; `test-sbt-upgrade-parity-scope.sh`: 13 checks). Example overlay e2e (`examples/scala-sbt-example`, `Gatling/testOnly *`) and template tests (`scripts/test-scala-sbt-template.sh`, `scripts/test-kotlin-gradle-template.sh`) require `publishLocal` and external template/CLI tooling and were not executed here.
