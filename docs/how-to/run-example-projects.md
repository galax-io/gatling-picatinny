# Run the Scala, Java, and Kotlin Example Simulations

Use this guide when you want to run or inspect the reference simulations in `examples/`. All three example projects mirror the same simulation structure (`Debug`, `Stability`, `MaxPerformance`) using WireMock for self-contained HTTP validation.

## Run the Scala (`sbt`) Example

`examples/scala-sbt-example` includes its own `build.sbt` and runs directly against a locally published `gatling-picatinny` artifact (or a published Maven Central version if you set `PICATINNY_VERSION`).

1. Publish `gatling-picatinny` locally from the repository root:

```bash
sbt 'set ThisBuild / version := "0.0.0-local"' publishLocal
```

2. Run the Gatling simulations from `examples/scala-sbt-example`:

```bash
cd examples/scala-sbt-example
PICATINNY_VERSION=0.0.0-local sbt 'Gatling/testOnly *'
```

To run a single simulation (such as `Debug` or `OpenNfrAssertionsE2E`), pass its full class name:

```bash
PICATINNY_VERSION=0.0.0-local sbt 'Gatling/testOnly org.galaxio.performance.picatinny.Debug'
```

## Run the Java (`Maven`) or Kotlin (`Gradle`) Overlays

`examples/java-maven-example` and `examples/kotlin-gradle-example` are source overlays without standalone `pom.xml` or `build.gradle.kts` files. Apply them on top of a project generated with the `galaxio` CLI:

1. Generate a base project:

```bash
# For Java (Maven)
galaxio template init gatling/java-maven --destination /tmp/picatinny-java

# For Kotlin (Gradle)
galaxio template init gatling/kotlin-gradle --destination /tmp/picatinny-kotlin
```

2. Copy the overlay sources and resources into the generated project:

```bash
# Java overlay
cp -R examples/java-maven-example/src/test/java/org/galaxio/performance/picatinny \
  /tmp/picatinny-java/src/test/java/org/galaxio/performance/picatinny
cp -R examples/java-maven-example/src/test/resources/* \
  /tmp/picatinny-java/src/test/resources/
```

```bash
# Kotlin overlay
cp -R examples/kotlin-gradle-example/src/gatling/kotlin/org/galaxio/performance/picatinny \
  /tmp/picatinny-kotlin/src/gatling/kotlin/org/galaxio/performance/picatinny
cp -R examples/kotlin-gradle-example/src/gatling/resources/* \
  /tmp/picatinny-kotlin/src/gatling/resources/
```

3. Add WireMock (`org.wiremock:wiremock:3.13.2` in `<scope>test</scope>` for Maven `pom.xml`, or `gatling("org.wiremock:wiremock:3.13.2")` for Gradle `build.gradle.kts`) and set the `gatling-picatinny` version in the generated build file to your target release (or publish locally with `sbt 'set ThisBuild / version := "0.0.0-local"' publishM2 publishLocal`), then run:

```bash
# Java (Maven)
mvn gatling:test

# Kotlin (Gradle)
./gradlew gatlingRun
```
