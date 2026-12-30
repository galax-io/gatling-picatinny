# Contributing

Thanks for contributing to this project.

## Setup

1. Fork and clone this repository.
2. Install dependencies from the project toolchain files.
3. Run the test suite (or build) before opening a pull request.

## Development Setup

The build pins **sbt `2.0.12`** in `project/build.properties`, targets Scala `2.13.18` and Java `17+`, and verifies Java `17` and `21` in CI.

> **Use `testOnly`, never `test`:** On sbt `2.x`, `test` aliases `testQuick` and can report success having run zero cached tests.

```bash
# Compile all scopes
sbt compile "Test/compile" "integration/Test/compile"

# Run unit and component tests (Docker-free)
sbt "Test/testOnly"

# Run integration tests (Docker required for Redis/Vault/Postgres Testcontainers)
sbt integration/testOnly

# Check formatting and Scalafix lints
sbt scalafmtCheckAll scalafmtSbtCheck "scalafixAll --check"

# Format and auto-fix Scala code
sbt scalafixAll scalafmtAll scalafmtSbt

# Check the coverage floors (Docker required)
sbt clean coverage "Test/testOnly" "integration/testOnly" coverageOff coverageReport coverageAggregate

# Run the benchmarks
sbt "benchmarks/Jmh/run"

# Run the shell suites and the scope rule of the sbt upgrade parity gate
rc=0; for t in scripts/*_test.sh .githooks/*_test.sh; do bash "$t" || rc=1; done; [ "$rc" = 0 ]
scripts/test-sbt-upgrade-parity-scope.sh
```

Turn the hooks on once per clone: `brew install lefthook sbt ktlint shfmt ruff`, then `scripts/install-hooks.sh`. The commit hook runs the jobs of `lefthook.yml` and then the unit tests, and CI checks the same.

## Pull requests

- Keep changes focused and clearly described.
- Link related issues (for example `Fixes #123`).
- Include a short test plan.
- Match existing code style (see [CODESTYLE.md](CODESTYLE.md)).

## Conduct

Be respectful and constructive in reviews and discussions.
