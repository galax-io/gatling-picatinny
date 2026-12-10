# Architecture & Design

This document explains the architectural choices and behavioral guarantees behind Gatling Picatinny's modules.

---

## Why Picatinny is `Test`-scoped and ships no `logback.xml`

Gatling simulations compile and run under `Test` scope (or Gradle's `gatling` source set), so Picatinny declares Gatling's core/HTTP/Redis dependencies as `Provided` and targets consumer `Test` scope.

Similarly, Picatinny logs via SLF4J (`scala-logging`) and deliberately omits `logback.xml` from its published JAR. Shipping a logging config in a library causes SLF4J/Logback's `"Resource [logback.xml] occurs multiple times on the classpath"` collision, where whichever JAR wins classpath ordering silently overrides the application's log levels and appenders. Keeping `logback.xml` in your project leaves you in full control while letting Picatinny route aligned, prefix-free banner/diagnostics blocks through a single dedicated SLF4J category (`org.galaxio.gatling.diagnostics`).

---

## How whole-word, last-segment secret masking works

Prior to `v1.23.0`, masking checked whether a configuration key path contained a sensitive substring anywhere in its name. That caused two opposite defects: benign keys such as `tokenBucketSize`, `apiKeyboard`, and `secretariat` were over-masked, while real secrets such as `passwordHash` or `secret_id` could slip through or be obscured inconsistently.

Picatinny's `ConfigValueMasking` fixes both issues by inspecting **only the last path segment** (after splitting on `.` and `/`), normalizing camelCase, `snake_case`, and `kebab-case` boundaries with `Locale.ROOT` (preventing Turkish/Azeri `I` → `ı` case-folding bugs on keys like `API_KEY` or `AUTHORIZATION`):

1. **Compound match:** any suffix-anchored contiguous word run matching `apikey`, `privatekey`, `clientsecret`, `accesskey`, `secretkey`, or any term in `picatinny.redaction.additionalSensitiveKeys`.
2. **Strong word + benign-tail guard:** standalone words (`password`, `passwd`, `pwd`, `secret`, `token`, `credential`, `credentials`, `passphrase`, `authorization`, `bearer`) trigger masking unless immediately followed by a structural metadata noun (`bucket`, `size`, `count`, `limit`, `length`, `timeout`, `ttl`, `interval`, `expiry`, `rotation`, `age`). Ambiguous tails like `id` or `name` are intentionally *not* exempted so `secret_id` remains masked.
3. **Suffix floor:** separator-less single words ending in a strong or compound term (`dbpassword`, `apisecret`, `accesstoken`) are always masked.

The same redaction instance masks `SimulationConfig` reads (including leaf-by-leaf inspection of nested `Config` objects), `Diagnostics` JVM `-D` flags, URL `user:password@` userinfo in `StartupBanner`, and `SigningKey.toString`.

---

## Why `Faker` uses lazy `Generator[A]` without a global seed

Eager random helpers evaluate at call time, making it awkward to build Gatling feeders or correlate fields inside one record. `Faker.*` returns a lazy `Generator[A]` (`() => A`) with `map`, `flatMap`, `zip`, and `filter`, so values are generated only when Gatling pulls a record for a virtual user.

### Thread safety and randomness sources

A single `Generator` or `GeneratedFeeder` instance is safe to share across all virtual users:

- **Most generators** draw from `java.util.concurrent.ThreadLocalRandom`.
- **`Faker.string.*`** (except `matching`), **`Faker.internet.{email, password}`**, **`Faker.phone.*`**, **`Faker.finance.pan`**, **`Faker.passport.ru`**, and **`Faker.ru.{ogrn, ogrnip}`** delegate to shared `scala.util.Random`.
- **`Faker.uuid.*`** uses `java.util.UUID.randomUUID()`.
- **`Faker.string.matching`** maintains one `Generex` automaton instance per thread via `ThreadLocal`.
- **`Faker.pl.pesel`** and **`Faker.finance.iban`** delegate to their underlying libraries' `java.util.Random`.

Because Gatling virtual users run concurrently across threads and several underlying generators rely on `ThreadLocalRandom`, `UUID.randomUUID()`, or third-party generators, the Faker API intentionally exposes **no global seed** — runs are non-deterministic by design.

---

## OpenNFR `v0.8.0` semantics and design boundaries

`OpenNfrAssertions` translates a subset of an OpenNFR `RequirementSet` (`opennfr.io/v1`) into Gatling assertions without silently dropping anything:

- **Total-and-loud refusal:** If 1 of 10 predicates in a document cannot be expressed in Gatling (for example `neq`, `sum`, `good`, or a non-ms/s duration unit), Picatinny produces **no** assertions and throws `OpenNfrException` listing every failure. Silently checking 9 of 10 requirements would give false confidence on a passing CI gate.
- **`loadtest.group.duration` vs. Gatling chart settings:** Gatling exposes `groupCumulatedResponseTime` (sum of operation durations inside the group, excluding pauses) to the assertion engine, whereas the wall-clock group duration metric is not assertable. Even if `gatling.charting.useGroupDurationMetric = true` switches the HTML report charts to wall-clock duration, assertions still evaluate cumulated response time.
- **Retired `http.client.request.duration`:** OpenNFR `v0.8.0` retired `http.client.request.duration` in favor of `loadtest.request.duration` and `loadtest.group.duration`. Picatinny refuses the old name rather than silently aliasing it so requirement files stay compliant with upstream OpenNFR.
- **Why guards belong on `selector: {}` (`opennfr#69`):** A requirement's `selector` binds both its `criteria` and its `guards`. Putting a "run actually executed traffic" guard under `{loadtest.request.name: "*"}` translates to Gatling's `forAll()`, which expands to zero assertions and passes vacuously when zero requests were recorded. Place minimum-count or minimum-rate guards on `selector: {}` (`global`).

---

## Single-clock bounded transactions and JWT/Storage guarantees

- **Transactions single clock & bound:** `StartTransactionAction` and `EndTransactionAction` both read from Gatling's single monotonic-epoch clock (`ctx.coreComponents.clock`) so start and end timestamps can never drift across wall-clock adjustments. Events flow asynchronously to `TransactionsActor` under a bounded `galaxio.transactions.maxInFlight` counter (default `100000`) to protect JVM memory if stats logging falls behind; dropped events are surfaced once at shutdown as `"transactions dropped"`.
- **JWT pre-compiled EL & signing cost:** `JwtGeneratorBuilder` and `ClaimsBuilder` pre-compile Gatling EL expressions once per builder instead of re-parsing `#{...}` on every virtual user. Because asymmetric signing (`RS256` 2048-bit ≈ `0.93 ms` vs `HS256` ≈ `5 µs`) dominates token generation CPU, generate tokens once per virtual user session rather than before each HTTP request.
- **`SessionStorage` snapshots & cookie jar:** `toFeeder` captures a snapshot of records currently in memory at simulation setup time. `restoreCookies` parses `Set-Cookie` strings and registers them via Gatling's `addCookie` DSL (domain + path `/`) so subsequent HTTP requests send cookies automatically without manual `Cookie` headers.
- **`ProfileBuilderNew` path containment:** `buildFromYaml` validates that the YAML path stays within `user.dir` (rejecting absolute paths and `..` directory traversal) before reading or parsing the file.
