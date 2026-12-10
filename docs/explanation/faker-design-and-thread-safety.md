# Why Faker Uses Lazy Generators

Picatinny's `Faker` API separates **describing** how a value is generated (`Generator[A]`) from **materializing** session maps (`GeneratedFeeder`), replacing the earlier eager `Random*Feeder` and `RandomDataGenerators` helpers.

## Laziness and Composition

In the legacy API, `RandomStringFeeder("s", 10)` returned a `Feeder[String]` directly, while `RandomDataGenerators.randomString` returned a `String` immediately. Because a `Feeder[T]` is already an `Iterator[Map[String, T]]`, combining multiple fields or modeling dependencies between fields (such as generating a `gender`, picking a `firstName` matching that gender, and deriving an `email` from the resulting `fullName`) required manual iterator zipping or imperative wrapper functions.

By returning a lazy `Generator[A]` (`() => A`), `Faker` keeps generation deferred until `.sample()` or Gatling feeder polling:

- `map` and `flatMap` compose generators without allocating intermediate collections or mutating shared state.
- `GeneratedFeeder` widens heterogeneous fields to `Feeder[Any]` only at the Gatling boundary—matching Gatling's `Session` attribute map—while `GeneratedFeeder.single` / `.toFeeder(name)` preserves strong value types `Feeder[A]` when only one field is needed.
- `FeederOps` (`withGenerated`, `renameKeys`, `withDefaults`, `requireKeys`) lets teams keep Gatling's native `csv(...)`, `jsonFile(...)`, and `jdbcFeeder(...)` sources as the system of record and enrich records inline rather than reimplementing file/database readers.

## Why `Faker.date.offset` Differs from `Faker.date.between`

When migrating off the deprecated `RandomDateFeeder`, choosing `Faker.date.between` changes the statistical distribution and boundaries:

- `RandomDateFeeder(name, P, N, ...)` picks a **discrete** whole-unit offset `k` in `[-N, P)` (inclusive lower bound `-N`, exclusive upper bound `P`) and computes `from.plus(k, unit)`.
- `Faker.date.between(from: LocalDateTime, to: LocalDateTime)` picks any **second** uniformly across `[from, to]`, and `Faker.date.past` / `future` operate on `LocalDate` (no time component).
- `Faker.date.offset(from, minOffset, maxOffset, unit)` preserves discrete `unit`-stepped arithmetic with **inclusive** bounds `[minOffset, maxOffset]`, matching `RandomDateFeeder` exactly when called with `(-N, P - 1)`.

## Thread Safety Across Virtual Users

Gatling executes thousands of concurrent virtual users across shared scenario definitions. Every `Faker` generator is safe to define once as a `val` and share across all virtual users:

- Primitive and national-ID generators draw from `ThreadLocalRandom.current()` (avoiding cross-thread lock contention).
- `Faker.string.matching` wraps `dk.brics.automaton`/`Generex` inside a `ThreadLocal` so each worker thread keeps its own automaton instance without synchronization or repeated regex compilation.
- Generators backed by `scala.util.Random`, `UUID.randomUUID()`, `iban4j`, or `pesel` delegate to thread-safe RNGs.

The deliberate trade-off is non-reproducibility: `Faker` exposes no global seed so virtual users never stall behind a single deterministic PRNG lock.
