# Transaction Timing and JWT Performance

## Pause-Inclusive Transactions vs. Gatling Groups

Gatling's built-in `group("name") { ... }` accumulates the response times of individual requests inside the group and excludes `pause(...)` calls by default. When a business workflow includes think times, polling loops, or multi-step user waits whose total wall-clock elapsed duration matters, `group` does not report that total unless configured separately—and even then Gatling's assertion DSL reads cumulated response time.

Picatinny's `SimulationWithTransactions` solves this by registering `TransactionsProtocol`, which starts a dedicated `TransactionsActor` backed by `TransactionTracker`:

- `startTransaction(name)` records the start timestamp from Gatling's monotonic clock (`coreComponents.clock`).
- `endTransaction(name)` (or `endTransaction(name, stopTime)`) reads the matching start timestamp using the **same monotonic clock** (avoiding wall-clock skew between start and end) and logs a request-style timing entry to `StatsEngine` covering the entire elapsed span, **including pauses**.
- To protect the JVM under extreme load if the actor falls behind, `TransactionTracker` tracks an atomic in-flight counter capped by `galaxio.transactions.maxInFlight` (default `100000`). Any dropped events are surfaced at simulation termination under the `"transactions dropped"` summary entry.

## JWT EL Compilation and Signing Cost

`JwtGeneratorBuilder` and `ClaimsBuilder` resolve Gatling EL expressions (`#{varName}`) dynamically per virtual user. To minimize per-token overhead:

- Header, payload, and `ClaimsBuilder` EL expressions are compiled **once per builder** (on first use via `lazy val`) rather than re-parsed on every virtual user iteration.
- The dominant cost for asymmetric algorithms is cryptographic signing itself, not EL evaluation. Measured via `JwtBenchmark` on an Apple M2 Pro (OpenJDK `17.0.10`):
  - **HS256** (static claims): `4.6 ± 0.1 µs` per token
  - **HS256** (5 EL claims): `5.5 ± 0.8 µs` per token
  - **RS256** (2048-bit key, 5 EL claims): `927.0 ± 28.0 µs` per token (~1 ms of CPU)

Because an RS256 signature takes roughly 200× longer than HS256, calling `setJwt` / `setJwtAsBearer` before every HTTP request inside a tight loop burns significant load-generator CPU. Minting the token once per virtual user (or only upon token expiry) and reusing `#{Authorization}` from the Gatling session keeps CPU overhead negligible.
