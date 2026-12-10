# Gatling Picatinny

[![CI](https://github.com/galax-io/gatling-picatinny/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/galax-io/gatling-picatinny/actions/workflows/ci.yml)
[![Tests](https://img.shields.io/github/actions/workflow/status/galax-io/gatling-picatinny/ci.yml?branch=main&label=tests)](https://github.com/galax-io/gatling-picatinny/actions/workflows/ci.yml)
[![Maven Central](https://img.shields.io/maven-central/v/org.galaxio/gatling-picatinny_2.13.svg?color=success)](https://search.maven.org/search?q=org.galaxio.gatling-picatinny)
[![codecov](https://codecov.io/gh/galax-io/gatling-picatinny/branch/main/graph/badge.svg)](https://codecov.io/gh/galax-io/gatling-picatinny)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

Gatling Picatinny is a `Test`-scoped DSL extension toolkit for Gatling 3.13 performance tests in Scala, Java, and Kotlin. It provides shared configuration with secret redaction, composable data feeders and a `Faker` API, JWT generation, Redis scenario actions, cross-scenario session storage, JSON/XML request body templates, YAML-driven traffic profiles, pause-inclusive transactions, startup workload banners, and OpenNFR-backed assertions.

---

## Compatibility

| Picatinny version | Gatling | Scala | Java | Branch |
|---|---|---|---|---|
| Latest (`1.31.0` — see [Releases][releases] · [Maven Central][maven]) | `3.13.5` (`3.13.x`) | `2.13` (`2.13.18`) | `17+` | `main` |
| `0.18.2` (legacy, unmaintained) | `3.11.x` | `2.13` | `17+` | — |

[releases]: https://github.com/galax-io/gatling-picatinny/releases
[maven]: https://search.maven.org/search?q=org.galaxio.gatling-picatinny

- **Gatling 3.13 (`3.13.x`)**: use the latest release from `main` (currently `1.31.0`).
- **Gatling 3.11 (`3.11.x`)**: use `0.18.2`. No new features or fixes are backported to `0.18.x`.

## Installation

Replace `VERSION` with the latest release tag (for example `1.31.0`).

### Scala (sbt)

```scala
libraryDependencies += "org.galaxio" %% "gatling-picatinny" % "VERSION" % Test
```

### Java / Kotlin (Gradle Kotlin DSL)

```kotlin
gatling("org.galaxio:gatling-picatinny_2.13:VERSION")
```

### Maven

```xml
<dependency>
  <groupId>org.galaxio</groupId>
  <artifactId>gatling-picatinny_2.13</artifactId>
  <version>VERSION</version>
  <scope>test</scope>
</dependency>
```

> **Legacy Gatling 3.11.x:** substitute `0.18.2` for `VERSION` in any of the snippets above.

## Quickstart

A minimal Scala simulation using `SimulationConfig` (for `baseUrl`, `intensity`, `rampDuration`, and `stageDuration`) and `Utility.banner` (emitted through SLF4J):

```scala
import io.gatling.core.Predef._
import io.gatling.http.Predef._
import org.galaxio.gatling.config.SimulationConfig._
import org.galaxio.gatling.utils.Utility

class Quickstart extends Simulation {
  private val httpProtocol = http.baseUrl(baseUrl)

  private val scn = scenario("Quickstart")
    .exec(http("home").get("/"))

  private val injection = (
    rampUsersPerSec(0).to(intensity).during(rampDuration),
    constantUsersPerSec(intensity).during(stageDuration),
  )

  Utility.banner(injection)

  setUp(scn.inject(injection._1, injection._2)).protocols(httpProtocol)
}
```

Add `src/test/resources/simulation.conf`:

```hocon
baseUrl = "http://localhost"
intensity = "60 rpm"
rampDuration = 1 minute
stageDuration = 5 minutes
```

Run the simulation and override any parameter with `-D`:

```bash
sbt -DbaseUrl=https://test.example.org -Dintensity="120 rpm" "Gatling/testOnly *"
```

Picatinny emits the startup banner and diagnostics through **SLF4J** (`org.galaxio.gatling.diagnostics`) and ships no `logback.xml`. Follow [Getting Started](docs/tutorials/getting-started.md) to configure `logback.xml` and build your first complete test.

## Documentation

The documentation follows the [Diátaxis](https://diataxis.fr/) structure so you can find the right kind of page for what you are doing:

### Tutorials — *learning-oriented*

| Guide | What you will build |
|---|---|
| [Getting Started](docs/tutorials/getting-started.md) | Your first simulation in Scala, Java, or Kotlin with config, logging, Faker feeders, JWT auth, and transactions |
| [Working with Examples](docs/tutorials/examples.md) | Touring and running the Scala, Java, and Kotlin example simulations under [`examples/`](examples) |

### How-to Guides — *task-oriented*

| Guide | Task |
|---|---|
| [Configuration & Logging](docs/how-to/configuration-and-logging.md) | Share `simulation.conf` settings, override with `-D`, render the SLF4J banner, and extend secret redaction |
| [Feeders & Test Data](docs/how-to/feeders-and-test-data.md) | Generate synthetic data with `Faker`, enrich CSV/JSON feeders, and pull records from Vault, HTTP, or env vars |
| [JWT Authentication](docs/how-to/jwt-authentication.md) | Sign HS*/RS*/ES* JWTs, load PEM keys, map session claims, and reuse tokens efficiently per virtual user |
| [Redis & Session Storage](docs/how-to/redis-and-session-storage.md) | Run Redis scenario actions, persist session records across runs, and restore cookies into Gatling's cookie jar |
| [Templates & Traffic Profiles](docs/how-to/request-templates-and-profiles.md) | Build escaped JSON/XML bodies, post classpath file templates, and load weighted scenarios from YAML/HOCON |
| [Transactions & Assertions](docs/how-to/transactions-and-assertions.md) | Measure pause-inclusive transaction durations and enforce OpenNFR `v0.8.0` or legacy NFR-YAML assertions |
| [Migration Guide](docs/how-to/migration.md) | Upgrade across releases (`v1.16.0`–`v1.31.0`) and migrate off deprecated feeders, Redis builders, and NFR-YAML |

### Reference — *information-oriented*

| Reference | Covers |
|---|---|
| [Configuration & Diagnostics](docs/reference/configuration-and-diagnostics.md) | `SimulationConfig`, `IntensityConverter`, `Utility`, startup banner/diagnostics flags, and redaction rules |
| [Faker API](docs/reference/faker-api.md) | Full catalog of `Faker.*`, `Generator`, `GeneratedFeeder`, `FakerData`, `Country`, `PhoneBuilder`, and `FakerApi` Java/Kotlin parity |
| [Feeders, Storage & Redis](docs/reference/feeders-storage-redis.md) | `VaultFeeder`, `EnvFeeder`, `HttpJsonFeeder`, `SeparatedValuesFeeder`, `SessionStorage` backends, and all 33 `RedisCommand`s |
| [JWT, Templates, Profile & Transactions](docs/reference/jwt-templates-profile-transactions.md) | Exact APIs, types, escaping rules, `JwtBenchmark` timings, path-containment rules, and `maxInFlight` bounds |
| [Assertions & OpenNFR](docs/reference/assertions-and-opennfr.md) | OpenNFR `v0.8.0` selectors, metrics, aggregations, operators, units, upstream disagreements, and legacy NFR-YAML |

### Explanation — *understanding-oriented*

| Topic | Explains |
|---|---|
| [Architecture & Design](docs/explanation/architecture-and-design.md) | SLF4J decoupling, whole-word secret masking, lazy thread-safe `Faker` generators, OpenNFR refusal/group-duration semantics, single-clock transactions, and RS256 cost |

## Development setup

The repository builds with **Scala `2.13.18`**, **Java `17+`** (`-release:17`), and **sbt `2.0.9`** (pinned in [`project/build.properties`](project/build.properties)).

> **Use `testOnly`, never `test`.** On sbt 2, `test` is `testQuick` and can report success having run zero tests from a cached run. Always run `Test/testOnly` or `integration/testOnly`.

```bash
# Compile root + integration projects
sbt compile

# Run unit tests (Docker-free)
sbt "Test/testOnly"

# Run integration tests (Docker / Testcontainers required)
sbt integration/testOnly

# Check formatting and lints
sbt scalafmtCheckAll scalafmtSbtCheck
sbt "scalafixAll --check"

# Apply formatting and scalafix fixes
sbt scalafmtAll scalafixAll
```

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) and [TESTING.md](TESTING.md).

## License

Apache License 2.0. See [LICENSE](LICENSE).
