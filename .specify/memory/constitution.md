# gatling-picatinny Constitution

## Scope

`gatling-picatinny` is a published library: a Gatling DSL extension (config,
feeders, transactions, assertions, JWT, Redis, diagnostics, profiles) with a
Java/Kotlin facade, released to Maven Central as
`org.galaxio:gatling-picatinny_2.13`. Its users are load-test projects outside
this repository, so every principle below protects what they compile and run
against.

## Core Principles

### I. Scala DSL as Source of Truth

The Scala DSL and runtime are the canonical implementation of every feature.
Java/Kotlin facades MUST be thin wrappers that delegate entirely to Scala core —
they MUST NOT reimplement logic that already exists there. Any facade that adds
business logic, conditional branching, or data transformation not present in the
Scala layer is a constitution violation.

Rationale: a user gets the same behavior from every language only when it is
written once; logic in two places drifts.

### II. Backward Compatibility (NON-NEGOTIABLE)

Gatling Picatinny is a published Maven Central library consumed by external teams.
All of the following are compatibility-sensitive and MUST NOT change without explicit
authorization and a corresponding version bump:

- Public Scala and Java API signatures
- DSL builder/syntax behavior
- Serialized config and profile formats (PureConfig keys, JSON field names)
- Feeder output shapes and session variable names

Version bump rules: PATCH for trivial additive changes (new overload, deprecates nothing);
MINOR for any addition that expands the public surface in a meaningful way; MAJOR for any
removal or behavioral redefinition. Internal `private`/`package-private` refactors are exempt.

Rationale: the teams that use the library upgrade it inside existing simulations
and cannot change them in step with it.

### III. Test Discipline (NON-NEGOTIABLE)

Testing follows the authoritative layered model in `TESTING.md` (mirrors how
`gatling/gatling` tests itself). Every behavior change is driven by a test that
failed first (**test-first** / TDD: red → green → refactor):

- Every behavior change is driven by a test that failed first, run via the verified commands in
  `.specify/memory/tdd-profile.md`: a test exists and has been observed failing, for the right
  reason, before the code that makes it pass; failure output is recorded in
  `specs/<feature>/tdd/cycle-log.md`.
- Test tasks are not optional: `tasks.md` places each behavior's test task before its
  implementation task, and the implementation task is not started until the test is red.
- Tests are never weakened, skipped, deleted, or filtered out to reach green. When a test
  and the code disagree, `spec.md` decides which is wrong.
- Every acceptance criterion in `spec.md` has at least one acceptance test that exercises the
  real entry point.
- Refactoring happens only on a green suite while keeping behavior tests intact.
- Test strength is verified, not assumed: mutation testing on the changed files where a
  mutation tool exists, and a deliberate-mutant spot check where it does not.
- A refactoring never changes a test in the same commit as a behavior change.
- Use `testOnly`, never `test`: on sbt 2 `test` is `testQuick` and passes having run zero tests.
- Integration gate (when touching Redis, diagnostics, JWT): `sbt integration/testOnly`.

All tests MUST assert exact real values with ≥1 negative/boundary case, have no
empty test bodies, commit no skipped/disabled tests, and never assert a mock against
a mock. The Gatling runtime/DSL MUST NOT be mocked where a real path exists.
Leaf-collaborator mocking is **plain ScalaMock only** (never Mockito).

The six layers — apply the one(s) that fit the change; they are NOT all mandatory per
change:

1. **Unit / functional** (`Test`, no Docker): pure functions AND HTTP-emitting code
   (`HttpJsonFeeder`, `THttpClient`) — the HTTP collaborator is mocked with ScalaMock;
   no real server in the library.
2. **DSL / action component** *(conditional)* (`Test`): Gatling DSL pieces with runtime
   behavior (actions, trackers, transactions, stateful builders) driven via a real
   `ActorSystem` + `RecordingStatsEngine` (the `transactions/Mocks` harness), no app run.
   **Feeder determinism and transaction-boundary behavior are covered HERE** (component
   layer), NOT by Testcontainers.
3. **External integration** (the `integration` subproject, ordinary `Test` config): two sub-classes —
   - **Container-backed** (Testcontainers MANDATORY): Redis side effects/session state,
     Vault feeders, JDBC storage — assert exact stored/read values against a real
     container; never a recording-proxy fake as the target.
   - **Non-container** (real state, no container): JWT generation/verification (real
     keys/crypto) and startup diagnostics (real JVM/console state) — real tests
     asserting real values (in the root project's `Test` or in the `integration` subproject), no Testcontainers required.
4. **Full Gatling e2e** (in the `examples/` overlays, run by `sbt 'Gatling/testOnly *'`): a real
   `Simulation` exercises picatinny DSL (feeders, JWT, transactions, converters) over real
   HTTP against a WireMock server that **echoes request values back**; Gatling **`check`**
   validates the RESPONSES (the feeder value + JWT round-trip). Assert on RESPONSE handling
   (`check`), NOT on what the mock received (`verify`) and NOT by re-decoding the request —
   that would be mock-testing-mock (forbidden); the JWT's crypto correctness is unit-tested in
   `JwtSpec`. WireMock lives ONLY in the overlay's test scope, never in the library. The library
   stays `Provided`/non-runnable (no `GatlingPlugin`). The Scala overlay runs here on sbt 2; the
   Scala (sbt 1), Java and Kotlin overlays run in `demo-repository`, on a build of the commit, on
   a pull request that touches the build or the code and on every commit of `main`.
5. **Compile guard** (`Test`): compile-only specs locking public DSL signatures.
6. **Facade delegation** (`Test`, JUnit 5): facade output == Scala-core output; no
   facade-only logic.

Coverage gate (`sbt-scoverage`): statement ≥75% / branch ≥66% (`coverageFailOnMinimum`); measured
81.40-81.44% / 75.33-75.49% on 2026-08-20, identical across both supported sbt majors within a run;
floor is data-driven (set just under measured) and ratcheted up as real coverage rises —
never padded with low-value tests on generated/benchmark code; benchmark sources are
excluded from the denominator (see TESTING.md "Coverage ratchet").

**Per-feature Test Sketch (planning gate)**: every `/speckit-plan` MUST include a
code-free "Test Model" section — for each functional requirement: the real case, the
chosen layer, and a prose assertion sketch. The planning checklist FAILS if it is
missing, empty, names no real case, or contains implementation/code.

Rationale: a library's defects show up in other people's load tests; a test seen
failing first, against real collaborators, is what shows a change does what it says.

### IV. Small, Focused Changes

Default to the minimal change that satisfies the task.

- Opportunistic refactors outside task scope are PROHIBITED.
- New dependencies MUST be explicitly authorized before adding to `build.sbt`.
- A new sbt plugin or build capability MUST state its availability on BOTH supported sbt majors.
  A capability available on only one major requires a recorded exemption (TESTING.md "Supported
  sbt majors") naming the capability, the unsupported major, the reason, and a revisit condition.
- Public API signature changes MUST be explicitly authorized.
- Changing serialized config/profile formats MUST be explicitly authorized.
- Complexity MUST be justified in the plan's Complexity Tracking table when a
  constitution principle is bent.
- **Documentation-only comments:** Code comments MUST be used strictly for documentation
  attached to packages or declarations (public API docs, docstrings, generated or contract
  documentation) and mandatory tool directives (`// Deprecated:`, `//nolint:` with reason,
  `//go:`, `# shellcheck disable=`, action SHA version pins, or compiler-warning suppressions).
  Explanatory comments inside function, method, or test bodies — whether explaining what or
  why, or excusing hacks, workarounds, or unclear code — are FORBIDDEN: fix the underlying
  code or design so it is self-explanatory. Where code you change holds such a comment, remove
  it and rework the code it excuses.

Rationale: a small change can be reviewed and taken back; every dependency and
every abstraction added to a library becomes its users' as well.

### V. Release Integrity

Release process is trunk-based with release branches.

Rules that MUST be followed without exception:

- Every minor version gets its own `release/X.Y.0` branch cut from `main`.
- Version tags (`vX.Y.Z`) are placed ONLY on `release/*` branches or `main`.
- Branch name MUST match the tag version family (`release/1.2.0` hosts `v1.2.0`, `v1.2.1`).
- Once a tag is pushed and Sonatype deployment starts, the tag MUST NOT be deleted.
- Version numbers MUST NOT be reused — Sonatype Central permanently rejects duplicates.
- Patch fixes land on `main` first, then are cherry-picked onto the release branch.
- Official publication to Maven Central runs on the DEFAULT sbt major (sbt 1.x). Before tagging,
  the full gate suite MUST be green on both supported majors.
- New or changed examples in `examples/` MUST compile against the published artifact
  version, not a local snapshot, before release. The Scala/sbt overlay MUST additionally build and
  run its e2e scenario under both supported sbt majors: sbt 2 in this repository, sbt 1 in
  `demo-repository`.
- Before tagging, the check of the commit in `demo-repository` MUST be green: its simulations and the
  Scala, Java and Kotlin examples run there on a build of this commit that is published nowhere.

Rationale: Maven Central is immutable; a wrong release cannot be taken back.

### VI. Stack Constraints

Technology stack is fixed. Exact versions are in `build.sbt` / `project/Dependencies.scala`
(source of truth), and the default sbt major in `project/build.properties`. Changes require
explicit authorization.

- Language: Scala 2.13.x; compile target Java 17 (`--release 17`); CI runtime Temurin 17 and 21.
- Gatling 3.13.x, `Provided` scope. Gatling MUST stay `Provided` — it is the host runtime, not a
  bundled dependency.
- Code style is scalafmt, enforced.

Rationale: a version change in a published library changes what every user's build
resolves and runs on.

## Governance

- This constitution supersedes every other practice document in the repository; `AGENTS.md`
  MUST agree with it, and where the two conflict this document wins. Operational guidance
  (commands, stack details, structure) lives in `AGENTS.md`.
- It is changed by a pull request that the maintainer merges.
- Versioning: MAJOR — a principle is removed or redefined incompatibly; MINOR — a principle is
  added or materially expanded; PATCH — wording with no change of meaning.
- A plan's Constitution Check names only the principles the change touches.
- A violation of a principle requires explicit justification in the plan's Complexity Tracking
  table.

**Version**: 2.2.0 | **Ratified**: 2026-06-20 | **Last Amended**: 2026-12-27
