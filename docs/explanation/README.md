# Explanation

Background concepts, architectural context, and design rationale behind Gatling Picatinny.

- [About the Architecture](architecture.md) — C4 system context, `Provided` dependency model, Scala core modules, and Java/Kotlin facade boundaries
- [How Secret Redaction and Logging Work](secret-masking-and-logging.md) — Why no `logback.xml` is bundled and how last-segment whole-word masking avoids leaks and false positives
- [Why Faker Uses Lazy Generators](faker-design-and-thread-safety.md) — Lazy `Generator[A]` composition, `offset` vs. `between`, and thread safety across virtual users
- [OpenNFR Translation and Reachability Semantics](opennfr-semantics.md) — Loud refusals, `loadtest.request.duration` vs. `loadtest.group.cumulated_duration`, `forAll` guard pitfalls, and exact decimal arithmetic
- [Transaction Timing and JWT Performance](transactions-and-jwt-performance.md) — Monotonic pause-inclusive transaction tracking and why RS256 tokens should be minted once per virtual user
