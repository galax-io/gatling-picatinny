# Working with Examples

The [`examples/`](../../examples) directory contains side-by-side Gatling simulations in **Scala**, **Java**, and **Kotlin** exercising Picatinny's feeders, `Faker` API, `SimulationConfig`, `Utility.banner` / `Utility.diagnostics`, `Jwt`, `SimulationWithTransactions`, `SessionStorage.restoreCookies` (Scala), and `OpenNfrAssertions` (Scala).

## What lives in `examples/`

| Directory | Language | Build tool | Layout | Simulations included |
|---|---|---|---|---|
| [`examples/scala-sbt-example`](../../examples/scala-sbt-example) | Scala (`2.13.18`) | sbt (`1.13.0` pinned) | Standalone sbt project (`build.sbt` + `src/test/`) | `Debug`, `Stability`, `MaxPerformance`, `OpenNfrAssertionsE2E` |
| [`examples/java-maven-example`](../../examples/java-maven-example) | Java | Maven | Source overlay (`src/test/`) — no `pom.xml` | `Debug`, `Stability`, `MaxPerformance` |
| [`examples/kotlin-gradle-example`](../../examples/kotlin-gradle-example) | Kotlin | Gradle | Source overlay (`src/gatling/`) — no `build.gradle.kts` | `Debug`, `Stability`, `MaxPerformance` |

> **Overlays vs. standalone:** `examples/scala-sbt-example` includes its own `build.sbt` (which reads `PICATINNY_VERSION`, defaulting to `0.0.0-ci-local` from `Resolver.mavenLocal`). `examples/java-maven-example` and `examples/kotlin-gradle-example` are source overlays designed to be copied onto a project scaffolded by the `galaxio` CLI.

## Step 1: Scaffold or build locally

### Scala (`examples/scala-sbt-example`)

If you are testing against your local checkout of Picatinny, publish it to your local Ivy/Maven cache first:

```bash
sbt publishLocal publishM2
```

Then run the Scala example with `PICATINNY_VERSION` set to the snapshot/published version (or scaffold a new project with `galaxio template init gatling/scala-sbt`):

```bash
cd examples/scala-sbt-example
PICATINNY_VERSION=<version> sbt "Gatling/testOnly *Debug"
```

### Java (`examples/java-maven-example`) and Kotlin (`examples/kotlin-gradle-example`)

1. Generate a project with the `galaxio` CLI (`galaxio template init gatling/java-maven` or `gatling/kotlin-gradle`).
2. Copy the files from `examples/java-maven-example/src/` or `examples/kotlin-gradle-example/src/` into the generated project.
3. Run the `Debug` simulation:

```bash
# Java (Maven)
mvn gatling:test -Dgatling.simulationClass=org.galaxio.performance.picatinny.Debug

# Kotlin (Gradle)
./gradlew gatlingRun --simulation=org.galaxio.performance.picatinny.Debug
```

## Step 2: Explore the simulations

Start with `Debug` in any language, then inspect `Stability`, `MaxPerformance`, and `OpenNfrAssertionsE2E`:

| Simulation | Purpose | Key Picatinny features demonstrated |
|---|---|---|
| `Debug` | Self-contained 1-user WireMock end-to-end check | `GeneratedPicatinnyFeeders` (`Faker`/`FakerApi`), legacy feeders, `Jwt.setJwt`, `CurrentDateFeeder`, `SimulationWithTransactions`, and (Scala) `SessionStorage.restoreCookies` role switching |
| `Stability` | Ramp + constant plateau profile | `SimulationConfig` (`intensity`, `rampDuration`, `stageDuration`, `testDuration`), `Utility.banner`, `Utility.diagnostics` |
| `MaxPerformance` | Stepped increment profile | `incrementUsersPerSec(intensity / stagesNumber).times(stagesNumber)...`, `Utility.banner`, `Utility.diagnostics` |
| `OpenNfrAssertionsE2E` *(Scala)* | Real Gatling run judged by an OpenNFR `RequirementSet` | `OpenNfrAssertions.fromYaml("src/test/resources/opennfr-e2e.yaml")` with [`opennfr-e2e.yaml`](../../examples/scala-sbt-example/src/test/resources/opennfr-e2e.yaml) |

## Step 3: Compare language patterns

Each example splits code into `cases/`, `feeders/`, `scenarios/`, and top-level simulations so you can compare idioms across languages:

- **Faker feeders:** compare [`GeneratedPicatinnyFeeders.scala`](../../examples/scala-sbt-example/src/test/scala/org/galaxio/performance/picatinny/feeders/GeneratedPicatinnyFeeders.scala) (`Faker.*` + `Predef._`), [`GeneratedPicatinnyFeeders.java`](../../examples/java-maven-example/src/test/java/org/galaxio/performance/picatinny/feeders/GeneratedPicatinnyFeeders.java) (`FakerApi.*`), and [`GeneratedPicatinnyFeeders.kt`](../../examples/kotlin-gradle-example/src/gatling/kotlin/org/galaxio/performance/picatinny/feeders/GeneratedPicatinnyFeeders.kt) (`FakerApi.*`).
- **Deprecated legacy feeders:** the examples retain `PicatinnyFeeders` alongside `GeneratedPicatinnyFeeders` for regression coverage. For new code, use the Faker API — see [How to Migrate Legacy Code](../how-to/migration.md).
