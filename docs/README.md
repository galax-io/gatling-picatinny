# Gatling Picatinny Documentation

Welcome to the documentation for **Gatling Picatinny** (`v1.31.0`, targeting Gatling `3.13.5`, Scala `2.13.18`, and Java `17+`). This documentation is organized into four Diátaxis quadrants so you can jump straight to the kind of help you need.

## Quadrants

- **[Tutorials](tutorials/README.md)** — Step-by-step lessons that walk you through building and running working Scala, Java, and Kotlin simulations from scratch.
- **[How-to Guides](how-to/README.md)** — Goal-oriented recipes for configuring environments, generating test data, signing JWTs, sharing state via Redis/`SessionStorage`, enforcing OpenNFR SLAs, and upgrading versions.
- **[Reference](reference/README.md)** — Complete, verified API, configuration, feeder, Faker, template, profile, assertion, and deprecation catalogs.
- **[Explanation](explanation/README.md)** — Architecture diagrams, design rationale, secret-masking semantics, OpenNFR reachability rules, and performance trade-offs.

## Quick Links by Topic

| Topic | How-to | Reference | Explanation |
|---|---|---|---|
| Configuration & Diagnostics | [Configure & mask secrets](how-to/configure-environments-and-mask-secrets.md) | [Config & diagnostics](reference/configuration-and-diagnostics.md) | [Secret redaction & logging](explanation/secret-masking-and-logging.md) |
| Feeders & Faker API | [Generate & enrich test data](how-to/generate-and-enrich-test-data.md) | [Feeders](reference/feeders.md) · [Faker API](reference/faker-api.md) | [Why Faker uses lazy generators](explanation/faker-design-and-thread-safety.md) |
| JWT | [Sign requests with JWT](how-to/sign-requests-with-jwt.md) | [JWT](reference/jwt.md) | [Transaction timing & JWT performance](explanation/transactions-and-jwt-performance.md) |
| Redis & SessionStorage | [Share state with Redis & storage](how-to/coordinate-state-with-redis-and-storage.md) | [Redis & SessionStorage](reference/redis-and-storage.md) | [About the architecture](explanation/architecture.md) |
| Templates & Profiles | [Build bodies & YAML profiles](how-to/build-bodies-and-profiles.md) | [Templates & profiles](reference/templates-and-profiles.md) | [About the architecture](explanation/architecture.md) |
| Transactions & OpenNFR | [Enforce NFRs with OpenNFR](how-to/enforce-nfr-assertions-with-opennfr.md) | [Transactions & assertions](reference/transactions-and-assertions.md) | [OpenNFR semantics](explanation/opennfr-semantics.md) |
| Examples & Upgrades | [Run examples](how-to/run-example-projects.md) · [Migrate & upgrade](how-to/migrate-and-upgrade.md) | [Deprecations](reference/deprecations.md) | — |
