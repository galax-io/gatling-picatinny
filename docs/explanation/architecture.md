# About the Architecture

Gatling Picatinny is a `Test`-scoped JVM library that extends Gatling `3.13.5` (Scala `2.13.18`, Java `17+`) without replacing the Gatling runtime or imposing a custom runner.

## System Context

```mermaid
flowchart LR
    author["Performance Engineer (Scala / Java / Kotlin)"]
    picatinny["Gatling Picatinny Library (Test-scoped extension)"]
    gatling["Gatling Runtime 3.13.5 (Provided host)"]
    sut["System Under Test (HTTP / WebSocket)"]
    vault["HashiCorp Vault (v1 KV)"]
    redis["Redis"]
    jdbc["SQL Database (JDBC)"]

    author -->|"writes Simulation, simulation.conf, YAML NFRs/profiles"| picatinny
    picatinny -->|"plugs Feeders, Actions, Assertions, Protocol into"| gatling
    gatling -->|"executes load"| sut
    picatinny -->|"reads secrets via THttpClient"| vault
    picatinny -->|"runs actions and persists SessionStorage"| redis
    picatinny -->|"persists SessionStorage rows"| jdbc
```

### Why Gatling Dependencies Are `Provided`

In `project/Dependencies.scala`, `gatling-core`, `gatling-core-java`, `gatling-http`, `gatling-http-java`, `gatling-redis`, `gatling-redis-java`, `gatling-commons`, `gatling-shared-model`, `gatling-shared-util`, and `fast-uuid` are declared in the `Provided` scope. Likewise, Picatinny declares no JDBC driver (`org.postgresql:postgresql` lives only on the unpublished `integration` subproject) and bundles no `logback.xml`.

This keeps consumer builds in full control of their Gatling runtime version, logging backend, and database driver mediation, preventing classpath collisions in downstream sbt, Maven, and Gradle projects.

## Library Modules and Facades

```mermaid
flowchart TB
    subgraph javaapi["Java and Kotlin Facades (org.galaxio.gatling.javaapi.*)"]
        jcfg["SimulationConfig / Utility"]
        jfaker["FakerApi / Feeders"]
        jjwt["Jwt / JwtKeysJ"]
        jtx["SimulationWithTransactions / Transactions"]
        jassert["OpenNfrAssertions / Assertions"]
        jprof["ProfileBuilderNew / TemplateSyntax / RedisClientPoolJava"]
    end

    subgraph core["Scala Core Modules (org.galaxio.gatling.*)"]
        cfg["config + diagnostics (ConfigManager, ConfigValueMasking, StartupBanner)"]
        feeders["feeders + faker (Faker, GeneratedFeeder, VaultFeeder, EnvFeeder, HttpJsonFeeder)"]
        jwt["utils.jwt (JwtGeneratorBuilder, ClaimsBuilder, JwtKeys)"]
        tx["transactions (TransactionsProtocol, TransactionsActor, TransactionTracker)"]
        opennfr["assertions.opennfr (Model, Reach, OpenNfrAssertions, JavaRender)"]
        legacy_assert["assertions.AssertionsBuilder (deprecated)"]
        tpl_prof["templates + profile (Syntax, Templates, ProfileBuilderNew, ProfileBuilder)"]
        redis_storage["redis + storage (GenericRedisActionBuilder, SessionStorage, StorageBackend)"]
    end

    jcfg --> cfg
    jfaker --> feeders
    jjwt --> jwt
    jtx --> tx
    jassert --> opennfr
    jprof --> tpl_prof
    jprof --> redis_storage
```

### Thin Delegation vs. Gatling Java-Wrapper Boundaries

Most Java/Kotlin facades (`SimulationConfig`, `Utility`, `FakerApi`, `Feeders`, `Jwt`, `JwtKeysJ`, `TemplateSyntax`, `ProfileBuilderNew`, `RedisClientPoolJava`) delegate directly to the Scala core so validation, parsing, and formatting logic live in one place.

Two areas handle Gatling's Java DSL boundary explicitly:

1. **OpenNFR assertions (`JavaRender.scala`):** `io.gatling.javaapi.core.Assertion` has a package-private constructor wrapping the core Scala `Assertion`. Rather than duplicating OpenNFR's YAML decoding and reachability rules inside `OpenNfrAssertions.java`, the Scala core resolves documents into a pure `Resolved` decision list (`OpenNfrAssertions.decisions`) and `JavaRender` applies each `Resolved` item against Gatling's Java `CoreDsl`. All validation and refusal logic stays single-sourced.
2. **Deprecated NFR-YAML assertions (`Assertions.java`):** The legacy `assertionFromYaml` path predates `JavaRender` and mirrors `AssertionsBuilder.scala` using Jackson YAML and Gatling's Java DSL. Both paths carry `@deprecated`/`@Deprecated` since `v1.18.0`.

### Scala-Only Modules

Three surfaces have no Java/Kotlin facade by design or historical scope:

- **`SessionStorage` (`org.galaxio.gatling.storage`):** Built around Scala `Record[Any]`, `ChainBuilder`, and `Option[StorageBackend]`.
- **`Templates` trait (`org.galaxio.gatling.templates.Templates`):** Mixin trait exposing `postTemplate` via Scala `ElFileBody` (Java/Kotlin simulations use `TemplateSyntax` for inline bodies or Gatling's native `ElFileBody`).
- **`EnvFeeder`, `HttpJsonFeeder`, and `ProfileBuilder` (v1):** Scala-only helpers (`ProfileBuilder` v1 relies on PureConfig `ClassTag` / `ConfigReader` type-class derivation).
