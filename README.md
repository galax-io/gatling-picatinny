# Gatling Picatinny

[![CI](https://github.com/galax-io/gatling-picatinny/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/galax-io/gatling-picatinny/actions/workflows/ci.yml)
[![Tests](https://img.shields.io/github/actions/workflow/status/galax-io/gatling-picatinny/ci.yml?branch=main&label=tests)](https://github.com/galax-io/gatling-picatinny/actions/workflows/ci.yml)
[![Maven Central](https://img.shields.io/maven-central/v/org.galaxio/gatling-picatinny_2.13.svg?color=success)](https://search.maven.org/search?q=org.galaxio.gatling-picatinny)
[![codecov](https://codecov.io/gh/galax-io/gatling-picatinny/branch/main/graph/badge.svg)](https://codecov.io/gh/galax-io/gatling-picatinny)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://www.apache.org/licenses/LICENSE-2.0)
[![Scala Steward badge](https://img.shields.io/badge/Scala_Steward-helping-blue.svg?style=flat&logo=data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAA4AAAAQCAMAAAARSr4IAAAAVFBMVEUAAACHjojlOy5NWlrKzcYRKjGFjIbp293YycuLa3pYY2LSqql4f3pCUFTgSjNodYRmcXUsPD/NTTbjRS+2jomhgnzNc223cGvZS0HaSD0XLjbaSjElhIr+AAAAAXRSTlMAQObYZgAAAHlJREFUCNdNyosOwyAIhWHAQS1Vt7a77/3fcxxdmv0xwmckutAR1nkm4ggbyEcg/wWmlGLDAA3oL50xi6fk5ffZ3E2E3QfZDCcCN2YtbEWZt+Drc6u6rlqv7Uk0LdKqqr5rk2UCRXOk0vmQKGfc94nOJyQjouF9H/wCc9gECEYfONoAAAAASUVORK5CYII=)](https://scala-steward.org)

Gatling DSL extensions library for Scala, Java, and Kotlin — structured config with secret masking, composable Faker data feeders, signed JWTs, Redis actions, `SessionStorage`, JSON/XML body templates, YAML traffic profiles, pause-inclusive transactions, startup diagnostics, and OpenNFR assertions.

## What and Why

Gatling Picatinny is a `Test`-scoped library that plugs into the standard Gatling `3.13.x` DSL without replacing the Gatling runtime or bundling a `logback.xml`. You write normal Gatling simulations and reach for Picatinny where the core DSL leaves gaps: environment config overrides, synthetic and external test data, JWT token minting, shared Redis/`SessionStorage` state, pause-inclusive transaction metrics, and OpenNFR `v0.8.0` SLA enforcement.

## Compatibility

| Picatinny version | Gatling | Scala | Java | Branch |
|---|---|---|---|---|
| `1.12.0` – latest (`v1.31.0`, [Releases][releases] · [Maven Central][maven]) | `3.13.x` (`3.13.5`) | `2.13` (`2.13.18`) | `17+` | `main` |
| `0.16.0` – `0.18.2` (archived) | `3.11.x` | `2.13` | `17+` | — |

`main` tracks the newest stable Gatling release; `0.18.2` is archived and no longer actively developed.

[releases]: https://github.com/galax-io/gatling-picatinny/releases
[maven]: https://search.maven.org/search?q=org.galaxio.gatling-picatinny

## Installation

Replace `VERSION` with the latest release (such as `1.31.0`; see [Releases][releases] or [Maven Central][maven]).

### Scala (`sbt`) — Gatling 3.13

```scala
libraryDependencies += "org.galaxio" %% "gatling-picatinny" % "VERSION" % Test
```

### Java / Kotlin (Gradle Kotlin DSL) — Gatling 3.13

```kotlin
gatling("org.galaxio:gatling-picatinny_2.13:VERSION")
```

### Maven — Gatling 3.13

```xml
<dependency>
  <groupId>org.galaxio</groupId>
  <artifactId>gatling-picatinny_2.13</artifactId>
  <version>VERSION</version>
  <scope>test</scope>
</dependency>
```

### Legacy — Gatling 3.11 (`0.18.2`)

- **sbt:** `libraryDependencies += "org.galaxio" %% "gatling-picatinny" % "0.18.2" % Test`
- **Gradle (Kotlin DSL):** `gatling("org.galaxio:gatling-picatinny_2.13:0.18.2")`
- **Maven:** `<artifactId>gatling-picatinny_2.13</artifactId>` with `<version>0.18.2</version>` and `<scope>test</scope>`

## Quickstart

Wire `SimulationConfig`, `GeneratedFeeder`, and `Utility.banner` into a standard Gatling simulation:

```scala
import io.gatling.core.Predef._
import io.gatling.http.Predef._
import org.galaxio.gatling.config.SimulationConfig._
import org.galaxio.gatling.feeders.faker._
import org.galaxio.gatling.feeders.faker.Predef._
import org.galaxio.gatling.utils.Utility

class Quickstart extends Simulation {
  val httpProtocol = http.baseUrl(baseUrl)
  val users        = GeneratedFeeder("email" -> Faker.internet.email())

  val scn = scenario("Quickstart")
    .feed(users)
    .exec(http("home").get("/").queryParam("email", "#{email}"))

  val injection = (
    rampUsersPerSec(0).to(intensity).during(rampDuration),
    constantUsersPerSec(intensity).during(stageDuration),
  )

  Utility.banner(injection)

  setUp(scn.inject(injection._1, injection._2)).protocols(httpProtocol)
}
```

Add `src/test/resources/simulation.conf` (and configure SLF4J in `logback.xml` — see [Configure Environment Overrides and Mask Custom Secrets](docs/how-to/configure-environments-and-mask-secrets.md#render-the-startup-banner-and-diagnostics-via-slf4j)):

```hocon
baseUrl = "http://localhost:8080"
intensity = "60 rpm"
rampDuration = 1 minute
stageDuration = 5 minutes
```

Override any key from the command line:

```bash
sbt -DbaseUrl=https://test.example.org -Dintensity="120 rpm" 'Gatling/testOnly *'
```

## Documentation

Browse the full [Documentation Hub](docs/README.md), organized into four Diátaxis quadrants:

- **[Tutorials](docs/tutorials/README.md)** — Follow step-by-step lessons in Scala, Java, and Kotlin to build your first Picatinny simulation and an authenticated checkout flow.
- **[How-to Guides](docs/how-to/README.md)** — Solve concrete tasks including secret masking, Faker/Vault feeders, JWT signing, Redis/`SessionStorage`, OpenNFR assertions, YAML profiles, running examples, and version migrations.
- **[Reference](docs/reference/README.md)** — Look up exact Scala/Java/Kotlin APIs, configuration keys, Faker catalogs, Redis commands, template syntax, OpenNFR tables, and deprecations.
- **[Explanation](docs/explanation/README.md)** — Understand the library architecture, SLF4J/masking design, lazy generator thread safety, OpenNFR reachability rules, and transaction/JWT performance characteristics.

## Examples

The `examples/` directory provides Scala (`examples/scala-sbt-example`, runnable directly against a locally published artifact), Java (`examples/java-maven-example`), and Kotlin (`examples/kotlin-gradle-example`) overlays covering `Debug`, `Stability`, and `MaxPerformance` simulations. See [Run the Scala, Java, and Kotlin Example Simulations](docs/how-to/run-example-projects.md).

## Development Setup

The build pins **sbt `2.0.9`** in `project/build.properties`, targets Scala `2.13.18` and Java `17+`, and verifies Java `17` and `21` in CI.

> **Use `testOnly`, never `test`:** On sbt `2.x`, `test` aliases `testQuick` and can report success having run zero cached tests.

```bash
# Compile all scopes
sbt compile "Test/compile" "integration/Test/compile"

# Run unit and component tests (Docker-free)
sbt "Test/testOnly"

# Run integration tests (Docker required for Redis/Vault/Postgres Testcontainers)
sbt integration/testOnly

# Check formatting and Scalafix lints
sbt scalafmtCheckAll scalafmtSbtCheck "scalafixAll --check"

# Format and auto-fix Scala code
sbt scalafixAll scalafmtAll scalafmtSbt

# Check the coverage floors (Docker required)
sbt clean coverage "Test/testOnly" "integration/testOnly" coverageOff coverageReport coverageAggregate

# Run the benchmarks
sbt Jmh/run

# Run the shell suites and the scope rule of the sbt upgrade parity gate
rc=0; for t in scripts/*_test.sh .githooks/*_test.sh; do bash "$t" || rc=1; done; [ "$rc" = 0 ]
scripts/test-sbt-upgrade-parity-scope.sh
```

Turn the hooks on once per clone: `brew install lefthook sbt ktlint shfmt ruff`, then `scripts/install-hooks.sh`. The commit hook runs the jobs of `lefthook.yml` and then the unit tests, and CI checks the same.

## Contributing and License

- Contributing guide: [CONTRIBUTING.md](CONTRIBUTING.md)
- Test model: [TESTING.md](TESTING.md)
- License: Apache License 2.0 ([LICENSE](LICENSE))
