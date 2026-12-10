# Gatling Picatinny

[![CI](https://github.com/galax-io/gatling-picatinny/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/galax-io/gatling-picatinny/actions/workflows/ci.yml)
[![Tests](https://img.shields.io/github/actions/workflow/status/galax-io/gatling-picatinny/ci.yml?branch=main&label=tests)](https://github.com/galax-io/gatling-picatinny/actions/workflows/ci.yml)
[![Maven Central](https://img.shields.io/maven-central/v/org.galaxio/gatling-picatinny_2.13.svg?color=success)](https://search.maven.org/search?q=org.galaxio.gatling-picatinny)
[![codecov](https://codecov.io/gh/galax-io/gatling-picatinny/branch/main/graph/badge.svg)](https://codecov.io/gh/galax-io/gatling-picatinny)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://www.apache.org/licenses/LICENSE-2.0)
[![Scala Steward badge](https://img.shields.io/badge/Scala_Steward-helping-blue.svg?style=flat&logo=data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAA4AAAAQCAMAAAARSr4IAAAAVFBMVEUAAACHjojlOy5NWlrKzcYRKjGFjIbp293YycuLa3pYY2LSqql4f3pCUFTgSjNodYRmcXUsPD/NTTbjRS+2jomhgnzNc223cGvZS0HaSD0XLjbaSjElhIr+AAAAAXRSTlMAQObYZgAAAHlJREFUCNdNyosOwyAIhWHAQS1Vt7a77/3fcxxdmv0xwmckutAR1nkm4ggbyEcg/wWmlGLDAA3oL50xi6fk5ffZ3E2E3QfZDCcCN2YtbEWZt+Drc6u6rlqv7Uk0LdKqqr5rk2UCRXOk0vmQKGfc94nOJyQjouF9H/wCc9gECEYfONoAAAAASUVORK5CYII=)](https://scala-steward.org)

Gatling Picatinny is a `Test`-scoped DSL extension library for Gatling 3.13.x.
It adds configuration loading, composable data feeders, signed JWT generation,
named transactions, Redis actions, JSON/XML body templates, session storage,
workload profiles, and YAML-based assertions on top of the standard Gatling
Scala, Java, and Kotlin APIs.

## Why use Gatling Picatinny

Core Gatling leaves teams building the same boilerplate in every load-testing
project: parsing `simulation.conf` overrides, redacting secrets from logs,
generating valid national IDs or formatted phone numbers, signing JWTs, and
restoring cookies across roles. Gatling Picatinny provides those helpers as
standard Gatling DSL components so you can keep writing normal simulations and
reach for extensions only where needed.

## Compatibility

Gatling Picatinny `main` tracks Gatling `3.13.x` (`3.13.5`), Scala `2.13`
(`2.13.18`), and Java `17+`. The latest tagged release is `v1.31.0`.

| Picatinny version | Gatling | Scala | Java | Branch |
|---|---|---|---|---|
| `1.12.0` – latest (`v1.31.0`) | `3.13.x` | `2.13` | `17+` | `main` |
| `0.16.0` – `0.18.2` (archived) | `3.11.x` | `2.13` | `17+` | — |

<!-- prettier-ignore -->
> [!NOTE]
> The `0.18.2` line for Gatling `3.11.x` is archived and receives no new
> development. Use the latest `1.x` release from `main` for new projects.

## Installation

Add Gatling Picatinny as a test dependency in your build tool. Replace
`VERSION` with the latest version from [Maven Central][maven] or the
[Releases][releases] page (for example, `1.31.0`).

[releases]: https://github.com/galax-io/gatling-picatinny/releases
[maven]: https://search.maven.org/search?q=org.galaxio.gatling-picatinny

### Scala (sbt)

Add the dependency to `build.sbt`:

```scala
libraryDependencies += "org.galaxio" %% "gatling-picatinny" % "VERSION" % Test
```

### Java or Kotlin (Gradle Kotlin DSL)

Add the dependency to `build.gradle.kts`:

```kotlin
gatling("org.galaxio:gatling-picatinny_2.13:VERSION")
```

### Java (Maven)

Add the dependency to `pom.xml`:

```xml
<dependency>
  <groupId>org.galaxio</groupId>
  <artifactId>gatling-picatinny_2.13</artifactId>
  <version>VERSION</version>
  <scope>test</scope>
</dependency>
```

## Quickstart

Follow these steps to wire `SimulationConfig` and the startup banner into a
minimal Gatling simulation:

1. Create `src/test/resources/simulation.conf` with shared workload settings:

   ```hocon
   baseUrl = "http://localhost"
   intensity = "60 rpm"
   rampDuration = 1 minute
   stageDuration = 5 minutes
   ```

2. Create a Scala simulation that reads those settings and emits the startup
   banner via SLF4J:

   ```scala
   import io.gatling.core.Predef._
   import io.gatling.http.Predef._
   import org.galaxio.gatling.config.SimulationConfig._
   import org.galaxio.gatling.utils.Utility

   class Quickstart extends Simulation {
     val httpProtocol = http.baseUrl(baseUrl)

     val scn = scenario("Quickstart").exec(http("home").get("/"))

     val injection = (
       rampUsersPerSec(0).to(intensity).during(rampDuration),
       constantUsersPerSec(intensity).during(stageDuration),
     )

     Utility.banner(injection)

     setUp(scn.inject(injection._1, injection._2)).protocols(httpProtocol)
   }
   ```

3. Run the simulation and optionally override any `simulation.conf` key with
   `-D` system properties:

   ```bash
   sbt -DbaseUrl=https://test.example.org -Dintensity="120 rpm" 'Gatling/testOnly *'
   ```

<!-- prettier-ignore -->
> [!IMPORTANT]
> Gatling Picatinny writes its banner and diagnostics through **SLF4J** and
> ships no `logback.xml`. Add the recommended configuration from
> [Logging and secret masking](docs/logging.md) so the banner renders without
> timestamps or level prefixes.

## Core capabilities

Use this tour to jump straight to the modules you need. Each section links to
its full Scala, Java, and Kotlin reference.

### Configuration and secret masking

`SimulationConfig` reads typed parameters (`baseUrl`, `intensity`, durations,
and custom keys) from `simulation.conf` with `-D` system-property overrides and
startup validation. Values are masked automatically in logs when the final key
segment matches a sensitive word such as `password`, `secret`, `token`,
`apiKey`, `bearer`, or `credentials`.

```scala
import org.galaxio.gatling.config.SimulationConfig._

val region = getStringParam("region")
http.baseUrl(baseUrl)
```

Read the full reference in [Configuration](docs/configuration.md) and
[Logging and secret masking](docs/logging.md).

### Feeders and the Faker API

Gatling Picatinny provides the composable **Faker API** (`Faker.*` in Scala,
`FakerApi` in Java and Kotlin) alongside `GeneratedFeeder` and data-source
feeders for HashiCorp Vault, environment variables, HTTP JSON endpoints, and
separated-value strings or collections.

```scala
import org.galaxio.gatling.feeders.faker.Predef._
import org.galaxio.gatling.feeders.faker._

val users = GeneratedFeeder(
  "email"  -> Faker.internet.email(),
  "phone"  -> Faker.phone.mobile(Country.RU, PhoneFormatMode.E164),
  "inn"    -> Faker.ru.inn.person(),
  "amount" -> Faker.finance.amount(BigDecimal(100), BigDecimal(5000)),
)
```

Read the full guides in [Feeders](docs/feeders.md) and
[Picatinny Faker API](docs/faker-api.md).

### JWT generation

Build HMAC (`HS*`) or asymmetric (`RS*`, `ES*`, `PS*`) tokens using raw
templates, `ClaimsBuilder` with Gatling EL placeholders, and `JwtKeys` /
`JwtKeysJ` PEM loaders, then attach them to sessions with `setJwt` or
`setJwtAsBearer`.

```scala
import org.galaxio.gatling.utils.jwt._

val tokenGen = jwt("HS256", "my-secret").defaultHeader
  .claims(ClaimsBuilder().subject("#{userId}").issuedAtNow)

exec(_.setJwtAsBearer(tokenGen))
```

Read the full reference in [JWT](docs/jwt.md).

### Transactions

Wrap multi-step flows in `startTransaction` and `endTransaction` on a
`SimulationWithTransactions` to measure end-to-end duration including pauses.

```scala
import org.galaxio.gatling.transactions.Predef._

exec(Actions.createEntity())
  .startTransaction("checkout")
  .exec(Actions.insertTest()).pause(2).exec(Actions.selectTest())
  .endTransaction("checkout")
```

Read the full reference in [Transactions](docs/transactions.md).

### Startup banner and diagnostics

Call `Utility.banner(...)` with your Gatling open or closed injection steps to
render an ASCII workload chart and timeline, and configure
`picatinny.diagnostics.enabled` and `picatinny.redaction.*` in
`simulation.conf`.

```hocon
picatinny.startup.banner.enabled = true
picatinny.diagnostics.enabled = false
picatinny.redaction.additionalSensitiveKeys = ["tenantRef"]
```

Read the full reference in [Logging and secret masking](docs/logging.md).

## Documentation map

Every module in Gatling Picatinny has a dedicated guide in `docs/`.

| Guide | What it covers |
|---|---|
| [Configuration](docs/configuration.md) | `SimulationConfig`, workload defaults, `IntensityConverter`, validation, and masking |
| [Feeders](docs/feeders.md) | `GeneratedFeeder`, `VaultFeeder`, `EnvFeeder`, `HttpJsonFeeder`, `SeparatedValuesFeeder`, and legacy feeders |
| [Picatinny Faker API](docs/faker-api.md) | Lazy `Generator[A]`, feeder enrichment syntax, all generator namespaces, thread safety, and `FakerApi` |
| [Logging and secret masking](docs/logging.md) | SLF4J `logback.xml`, startup banner, JVM diagnostics, redaction rules, and `1.23.0` migration |
| [JWT](docs/jwt.md) | HMAC/RSA/EC signing, `ClaimsBuilder`, claim merging, PEM key loading, and RS256 benchmark data |
| [Redis](docs/redis.md) | Redis commands as Gatling actions, `.saveAs`, `.requestName`, and Java/Kotlin `RedisClientPoolJava` |
| [Storage](docs/storage.md) | Scala `SessionStorage`, JSON/Redis/JDBC backends, and `restoreCookies` cookie-jar support |
| [Templates](docs/templates.md) | JSON and XML body DSL, `TemplateSyntax` for Java/Kotlin, escaping rules, and `postTemplate` |
| [Transactions](docs/transactions.md) | `SimulationWithTransactions`, `startTransaction`, and `endTransaction` across Scala, Java, and Kotlin |
| [Profile](docs/profile.md) | v2 YAML `ProfileBuilderNew` (Scala/Java/Kotlin) and v1 PureConfig `ProfileBuilder` (Scala) |
| [Assertions](docs/assertions.md) | Deprecated NFR-YAML assertions (`assertionFromYaml`) |
| [OpenNFR assertions](docs/opennfr.md) | Experimental `OpenNfrAssertions.fromYaml` tracking OpenNFR `v0.8.0` |
| [Examples and testing](docs/examples.md) | Scala, Java, and Kotlin examples under `examples/` and how to run them |
| [Migration guide](docs/migration.md) | Release upgrade notes (`v1.16.0`–`v1.31.0`) and deprecation replacements |

## Development setup

The repository builds from a single unmodified checkout under **sbt 2**
(`2.0.9`, pinned in `project/build.properties`) and supports **sbt 1** via
`--sbt-version` for cross-verification.

<!-- prettier-ignore -->
> [!IMPORTANT]
> Always use `testOnly`, never bare `test`. On sbt 2, `test` runs `testQuick`
> and reports success having executed zero tests from its global disk cache
> even after `clean` or deleting `target/`.

Run the following commands from the repository root:

```bash
# Compile all scopes
sbt compile

# Run unit and component tests (Docker-free)
sbt "Test/testOnly"

# Run Testcontainers integration tests (Docker required)
sbt integration/testOnly

# Check code formatting and scalafix rules
sbt scalafmtCheckAll scalafmtSbtCheck "scalafixAll --check"

# Apply formatting and scalafix fixes
sbt scalafixAll scalafmtAll scalafmtSbt

# Run unit tests against sbt 1
sbt --sbt-version 1.13.0 "Test/testOnly"
```

## Contributing and license

Contributions follow the workflow in [CONTRIBUTING.md](CONTRIBUTING.md) and the
testing architecture in [TESTING.md](TESTING.md). Gatling Picatinny is
licensed under the [Apache License 2.0](LICENSE).
