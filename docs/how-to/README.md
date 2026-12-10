# How-to Guides

Task-focused guides for solving concrete load-testing goals with Gatling Picatinny.

- [Configure Environment Overrides and Mask Custom Secrets](configure-environments-and-mask-secrets.md) — Parameterize runs with `simulation.conf` and `-D`, render the SLF4J banner, and mask project-specific secrets
- [Generate and Enrich Realistic Test Data](generate-and-enrich-test-data.md) — Compose correlated Faker records, enrich CSV feeders, and read Vault, environment, or HTTP JSON sources
- [Sign Requests with JWT Tokens](sign-requests-with-jwt.md) — Mint HMAC and RSA/EC JWTs with EL claims and reuse them across requests
- [Share Test State with Redis and SessionStorage](coordinate-state-with-redis-and-storage.md) — Run Redis scenario commands, persist session records between runs, and restore cookies into the jar
- [Enforce Non-Functional Requirements with OpenNFR](enforce-nfr-assertions-with-opennfr.md) — Translate SLAs into OpenNFR `v0.8.0` YAML and attach them to Gatling simulations
- [Build Dynamic Request Bodies and YAML Traffic Profiles](build-bodies-and-profiles.md) — Build escaped JSON/XML payloads, load classpath templates, and parse weighted traffic profiles
- [Run the Scala, Java, and Kotlin Example Simulations](run-example-projects.md) — Execute the WireMock-backed example simulations locally
- [Upgrade Across Picatinny Releases and Replace Deprecated APIs](migrate-and-upgrade.md) — Adapt to behavioral changes from `v1.16.0`+ and migrate off deprecated APIs
