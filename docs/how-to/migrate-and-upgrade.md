# Upgrade Across Picatinny Releases and Replace Deprecated APIs

Use this guide when upgrading from an older Picatinny version (`1.16.0`+) or replacing deprecated feeders, helpers, Redis actions, and NFR-YAML assertions.

## Version Upgrade Matrix

| Version | Focus | Kind | Action required |
|---|---|---|---|
| **v1.31.0+** | Preparation for `2.0.0` | Deprecations | Numeric `since = "1.31.0"` on deprecated Redis actions/builders, `ProfileBuilder`, `Random*Feeder`, `RegexFeeder`, and `RandomDataGenerators` helpers (Java `FakerApi` adds `fromAlphabet`, `lengthBetween`, `floatBetween`). If your build uses `-deprecation -Werror`, see the compiler-flag recipe below. |
| **v1.23.0** | Secret masking & logging | Behavioral | Add your own `logback.xml` (Picatinny no longer ships one); capture banner/diagnostics via SLF4J category `org.galaxio.gatling.diagnostics`; declare custom sensitive keys in `picatinny.redaction.additionalSensitiveKeys`. |
| **v1.22.0** | Config & cookie fixes | Behavioral | Remove manual `Cookie` headers after `restoreCookies` (cookies now auto-send via the jar); remove any workarounds for truncated decimal `intensity` or exclusive `randomValue` upper bounds. |
| **v1.21.0** | Feeders, Generators & JWT | Correctness | Re-baseline tests that asserted on old malformed feeder/generator/JWT outputs. |
| **v1.20.0** | Storage, JDBC & Vault | Correctness | Backward-compatible hardening; no code changes required. |
| **v1.19.0** | Template output fixes | Correctness | Re-baseline snapshots of previously malformed JSON/XML template bodies. |
| **v1.18.0** | NFR-YAML assertions | Correctness | `assertionFromYaml` deprecated; fractional error rates accepted; duplicate assertions eliminated. |
| **v1.16.0** | Transactions reliability | Correctness | Re-baseline transaction metrics if you worked around earlier timing/actor bugs. |

## Adapt to `v1.23.0` Logging and Secret Masking

### 1. Restore Banner Output via SLF4J

`Utility.banner(...)` and `Utility.diagnostics()` emit via SLF4J (`org.galaxio.gatling.diagnostics`) instead of `println`. If your banner disappeared after upgrading, configure `src/test/resources/logback.xml` using the snippet in [Configure Environment Overrides and Mask Custom Secrets](configure-environments-and-mask-secrets.md#render-the-startup-banner-and-diagnostics-via-slf4j). Toggle output with `-Dpicatinny.startup.banner.enabled=false` rather than log levels.

### 2. Review Custom Keys Under Whole-Word Masking

Masking now inspects the **last path segment** by whole word instead of raw substring matching:

- Keys such as `tokenBucketSize`, `apiKeyboard`, and `secretariat` are no longer masked automatically.
- Keys such as `passwordHash`, `tokenValue`, and `secret_id` are now masked automatically.

If a non-standard key name should remain redacted, add it to `picatinny.redaction.additionalSensitiveKeys` in `simulation.conf`:

```hocon
picatinny.redaction {
  additionalSensitiveKeys = ["secretariat", "tenantRef"]
}
```

## Adapt to `v1.22.0` Cookie Jar and Decimal Intensity Changes

### Remove Redundant `Cookie` Headers After `restoreCookies`

`SessionStorage.restoreCookies` now writes cookies directly into Gatling's cookie jar for the target domain:

**Before:**

```scala
val storage = SessionStorage()

exec(storage.restoreCookies("savedSetCookie", "example.com"))
  .exec(http("api").get("/data").header("Cookie", "#{sid}"))
```

**After:**

```scala
val storage = SessionStorage()

exec(storage.restoreCookies("savedSetCookie", "example.com"))
  .exec(http("api").get("/data"))
```

### Verify Decimal `intensity` Values

Strings such as `intensity = "0.25 rps"` now parse with full precision (`0.25` rps instead of `0.2` rps), and malformed values such as `"1.2.3 rps"` fail fast with `SimulationConfigException`.

## Migrate Deprecated Feeders and Helpers to Faker

### Simple Feeder Replacements

**Before:**

```scala
import org.galaxio.gatling.feeders._

val names = RandomStringFeeder("name", 10)
val inns  = RandomNatITNFeeder("inn")
```

**After:**

```scala
import org.galaxio.gatling.feeders.faker._
import org.galaxio.gatling.feeders.faker.Predef._

val names = GeneratedFeeder.single("name", Faker.string.alphanumeric(10))
val inns  = GeneratedFeeder.single("inn", Faker.ru.inn.person())
```

### Replacing `RandomDateFeeder` Exactly

`RandomDateFeeder(name, P, N, pattern, from, unit, tz)` draws whole-unit offsets in `[-N, P)` (exclusive upper bound). Use `Faker.date.offset` (inclusive bounds, so `P - 1`), **not** `Faker.date.between`:

```scala
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

val created = GeneratedFeeder.single(
  "createdAt",
  Faker.date.formatDateTime(
    Faker.date.offset(LocalDateTime.now(), -N, P - 1, ChronoUnit.DAYS),
    "yyyy-MM-dd",
  ),
)
```

Two edge cases:

- When `P == 0 && N == 0`, call `Faker.date.offset(from, 0, 0, unit)`.
- When formatting with zone tokens (`z`, `XXX`, `VV`), map through `.atZone(tz)` first:

```scala
Faker.date
  .offset(from, -N, P - 1, unit)
  .map(_.atZone(tz).format(DateTimeFormatter.ofPattern(pattern)))
```

See the [Deprecations Reference](../reference/deprecations.md) for the complete mapping of all `Random*Feeder`, `RegexFeeder`, and `RandomDataGenerators` symbols.

## Migrate from Deprecated `assertionFromYaml` to OpenNFR

`assertionFromYaml` is deprecated since `v1.18.0`. To move to the experimental OpenNFR `v0.8.0` loader (`OpenNfrAssertions.fromYaml`), translate each NFR-YAML entry:

1. Replace the envelope with `apiVersion: opennfr.io/v1` and `kind: RequirementSet`.
2. Map each Russian key to its OpenNFR predicate (`op: lt` matches the legacy implicit `<` check):
   - `99 перцентиль времени выполнения` → `{metric: loadtest.request.duration, aggregation: p99, op: lt, unit: ms}`
   - `95 / 75 / 50 перцентиль времени выполнения` → `aggregation: p95 / p75 / p50`
   - `Максимальное время выполнения` → `aggregation: max`
   - `Процент ошибок` → `{bad: {error.type: "*"}, aggregation: rate, op: lt, unit: "%"}`
3. Map scopes:
   - `all` → `selector: {}`
   - `GET /test/email` → `{loadtest.request.name: GET /test/email}`
   - `myGroup / GET /test/id` → `{loadtest.group.name: [myGroup], loadtest.request.name: GET /test/id}`
   - `myGroup` (group only) → `{loadtest.group.name: [myGroup]}` with `metric: loadtest.group.duration`
4. Split out any unassertable keys (such as custom/APDEX metrics that NFR-YAML skipped with a warning), because OpenNFR refuses documents containing unrenderable predicates.

See [Enforce Non-Functional Requirements with OpenNFR](enforce-nfr-assertions-with-opennfr.md) and the [Transactions and Assertions Reference](../reference/transactions-and-assertions.md) for the full rule set.

## Prepare for `2.0.0`

### Keep `-Werror` Builds Green During Migration

If your Scala project compiles with `-deprecation -Werror`, downgrade only Picatinny deprecation notices to warnings while migrating call sites:

```scala
scalacOptions += raw"-Wconf:cat=deprecation&origin=org\.galaxio\..*:w"
```

### APIs Changing in `2.0.0` Without a `1.x` Replacement

These APIs are **not** marked `@deprecated` in `1.x` so existing `-Werror` builds remain green until replacements ship in `2.0.0`:

- **`SimulationWithTransactions` (Scala & Java):** planned redesign around Gatling native group-based transactions; `startTransaction`/`endTransaction` flat scripts will remain documented with their compatibility boundaries.
- **Module splits:** Redis actions, JWT signing helpers, JDBC session storage, and external national-ID Faker generators are planned to move into dedicated optional artifacts in `2.0.0` so the core library has a smaller classpath.
- **Java `Feeders.RandomDateRangeFeeder`:** use Scala `Faker.date.range` with `GeneratedFeeder.records` today; a Java facade helper is planned for `2.0.0`.

See the [Deprecations Reference](../reference/deprecations.md) for the full table of symbols already deprecated with replacements in `1.x`.
