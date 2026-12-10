# Migration Guide

Use this guide when upgrading across Gatling Picatinny releases (`v1.16.0`–`v1.31.0`) or migrating off deprecated APIs.

## Version upgrade matrix

Releases after `v1.23.0` through `v1.31.0` preserve source and binary compatibility (with `OpenNfrAssertions` documented as experimental).

| Version | Focus | Kind | Action on upgrade |
|---|---|---|---|
| **v1.24.0 – v1.31.0** | Experimental OpenNFR `v0.8.0` assertions (`OpenNfrAssertions`), expanded `Faker` national IDs & date/regex generators, `EnvFeeder`/`HttpJsonFeeder`/`VaultFeeder.fromPaths`, pre-compiled JWT EL resolution, `Templates` JAR-safe discovery, `JdbcStorageBackend` dialect support, sbt 2 build parity | Additive / fixes | No breaking API changes. Ensure `simulation.conf` / OpenNFR docs use `loadtest.request.duration` rather than retired `http.client.request.duration` |
| **v1.23.0** | Secret masking & leak prevention | Behavioral | Banner/diagnostics move to SLF4J (`org.galaxio.gatling.diagnostics`); library ships no `logback.xml`; secret masking becomes whole-word on last path segment |
| **v1.22.0** | Config & cookie fixes | Behavioral | `restoreCookies` registers cookies in Gatling's cookie jar (auto-sent); decimal `intensity` parses exact precision; `randomValue` upper bound documented exclusive |
| **v1.21.0** | Feeders, Generators & JWT correctness | Correctness | Re-baseline tests pinned to previously incorrect output; no API change |
| **v1.20.0** | Storage, JDBC & Vault security | Correctness | Backward-compatible hardening; no code change |
| **v1.19.0** | Template output fixes | Correctness | Re-baseline snapshots of previously malformed rendered bodies |
| **v1.18.0** | Assertions correctness (NFR YAML) | Correctness | Re-check assertions; `assertionFromYaml` marked `@deprecated` |
| **v1.16.0** | Transactions reliability | Correctness | Re-baseline transaction stats if asserting on old behavior |

---

## Upgrading to `v1.23.0+` (SLF4J banner & whole-word secret masking)

### 1. Add `logback.xml` for the startup banner and diagnostics

`Utility.banner(...)` and `Utility.diagnostics()` emit a single `INFO` event through SLF4J logger `org.galaxio.gatling.diagnostics` instead of `println` to `stdout`, and Picatinny ships no `logback.xml`.

- **If your banner disappeared after upgrading:** add the `BANNER` appender for `org.galaxio.gatling.diagnostics` shown in [How to Configure Simulations, Logging, and Secret Masking](configuration-and-logging.md#configure-slf4j--logback-for-the-startup-banner).
- **If CI greps `stdout`:** capture the SLF4J console output or attach a file appender to `org.galaxio.gatling.diagnostics`.
- **To toggle banner/diagnostics:** use `picatinny.startup.banner.enabled` (default `true`) and `picatinny.diagnostics.enabled` (default `false`), not log levels.

### 2. Review custom sensitive config keys

Masking now inspects the **last path segment** using whole-word / compound rules rather than raw substrings:

| Key | Before (`<= 1.22`) | After (`1.23.0+`) |
|---|---|---|
| `tokenBucketSize`, `apiKeyboard`, `secretariat` | Masked (false positive) | **Visible** |
| `passwordHash`, `tokenValue`, `secret_id` | Visible (missed) | **Masked** (`******`) |
| `roleId`, `roleIdPrefix` | Visible | Visible |
| `db.password`, `apiKey`, `clientSecret` | Masked | Masked |

Before (`<= 1.22`, `secretariat` masked by substring accident):

```hocon
tenant.secretariat = "value"
```

After (`1.23.0+`, declare custom terms explicitly):

```hocon
picatinny.redaction {
  additionalSensitiveKeys = ["secretariat"]
  replacement = "******"
}
```

### 3. Redacted `SigningKey` and nested `Config` logging

- `SigningKey.StringSecret` and `SigningKey.AsymmetricKey` now render `StringSecret(******)` / `AsymmetricKey(******)` in `toString`. JWT signing uses `.value` and is unchanged.
- `SimulationConfig.getConfigParam` logs nested `Config` objects leaf-by-leaf so a benign parent name cannot expose a secret child key.

---

## Upgrading to `v1.22.0+` (`restoreCookies`, `intensity`, `randomValue`)

### `restoreCookies` puts cookies in the jar

`SessionStorage.restoreCookies(setCookieField, domain)` previously only wrote session attributes (`name -> value`), requiring a manual `Cookie` header. It now also registers cookies in Gatling's cookie jar for `domain` with path `/`.

Before:

```scala
exec(storage.restoreCookies("savedSetCookie", "example.com"))
  .exec(http("api").get("/data").header("Cookie", "#{sid}"))
```

After (drop the manual `Cookie` header):

```scala
exec(storage.restoreCookies("savedSetCookie", "example.com"))
  .exec(http("api").get("/data"))
```

### Decimal `intensity` parses full precision

`intensity = "0.25 rps"` now parses as `0.25` rps (previously truncated to `0.2` rps), and malformed values like `"1.2.3 rps"` fail fast with `SimulationConfigException`.

### `randomValue(min, max)` upper bound is exclusive

`RandomDataGenerators.randomValue(1, 10)` has always returned `1..9` (exclusive `max`). Prefer `Faker.number.int(1, 10)` where both bounds are inclusive.

---

## Deprecations and replacements

Per Picatinny's semantic versioning policy, deprecated APIs continue to work and are removed no earlier than `2.0.0+`.

| Deprecated API | Since | Replacement |
|---|---|---|
| `Random*Feeder` (`RandomDateFeeder`, `RandomDateRangeFeeder`, `RandomDigitFeeder`, `RandomJurITNFeeder`, `RandomKPPFeeder`, `RandomNatITNFeeder`, `RandomOGRNFeeder`, `RandomPANFeeder`, `RandomPSRNSPFeeder`, `RandomPhoneFeeder`, `RandomRangeStringFeeder`, `RandomRusPassportFeeder`, `RandomSNILSFeeder`, `RandomStringFeeder`, `RandomUUIDFeeder`) | `faker-api` | `Faker.*` + `GeneratedFeeder` (see [Faker API Reference](../reference/faker-api.md)) |
| `RegexFeeder` (Scala & `Feeders.RegexFeeder` Java) | `faker-api` | `Faker.string.matching(pattern)` + `GeneratedFeeder` |
| `RandomDataGenerators` helpers (`randomString`, `randomUUID`, `randomValue`, `randomDate`, `randomPAN`, `randomOGRN`, `randomPSRNSP`, `randomKPP`, `randomNatITN`, `randomJurITN`, `randomSNILS`, `randomRusPassport`) | `faker-api` | `Faker.*` methods (see mapping tables below) |
| `RedisSaddAction`, `RedisSremAction`, `RedisDelAction` | `picatinny 0.x` | `GenericRedisActionBuilder` with `RedisCommand.Sets.SAdd` / `RedisCommand.Sets.SRem` / `RedisCommand.Keys.Del` |
| `AssertionsBuilder.assertionFromYaml`, `javaapi.Assertions.assertionFromYaml`, `AssertionBuilderException` | `1.18.0` | `OpenNfrAssertions.fromYaml` (experimental, OpenNFR `v0.8.0`) — see [Assertions & OpenNFR Reference](../reference/assertions-and-opennfr.md) |

### Migrating `RandomDataGenerators` to `Faker`

| Deprecated helper | Faker replacement | Notes |
|---|---|---|
| `randomString(alphabet)(length)` | `Faker.string.fromAlphabet(alphabet, length)` | Same error checks (`alphabet` non-empty, `length > 0`) |
| `randomUUID` | `Faker.uuid.string` | Canonical lowercase UUID string |
| `randomValue[T]()` | `Faker.number.int(Int.MinValue, Int.MaxValue)` / `.long(...)` / `.float(0f, 1f)` / `.double(0.0, 1.0)` | `int`/`long` bounds are inclusive; `float`/`double` are `[min, max)` |
| `randomValue[T](max)` | `int(0, max - 1)` / `long(0L, max - 1)` / `float(0f, max)` / `double(0.0, max)` | If `max < 0` for `Float`/`Double`, pass `(max, 0)` |
| `randomValue[T](min, max)` | `int(min, max - 1)` / `long(min, max - 1)` / `float(min, max)` / `double(min, max)` | When `min == max`, use `int(min, min)` / `long(min, min)` |
| `randomDate(P, N, pattern, from, unit, tz)` | `Faker.date.formatDateTime(Faker.date.offset(from, -N, P - 1, unit), pattern)` | See edge cases below |
| `randomDate(offset, pattern, from, unit, tz)` | `offset > 0`: `offset(from, 1, max(1, offset - 1), unit)`; `offset < 0`: `offset(from, min(-1, offset + 1), -1, unit)` | Format with `Faker.date.formatDateTime(..., pattern)` |
| `randomPAN(bins*)` | `Faker.finance.pan(bins: _*)` | Direct replacement |
| `randomNatITN` / `randomJurITN` | `Faker.ru.inn.person()` / `Faker.ru.inn.company()` | Direct replacement |
| `randomOGRN` / `randomPSRNSP` / `randomKPP` / `randomSNILS` | `Faker.ru.ogrn()` / `ogrnip()` / `kpp()` / `snils()` | Direct replacement |
| `randomRusPassport` | `Faker.passport.ru()` | Direct replacement |

### Migrating `RandomDateFeeder` to `Faker.date.offset`

`RandomDateFeeder` picks a discrete whole-unit step in `[-negativeDelta, positiveDelta)` (**exclusive** upper bound). `Faker.date.offset` has **inclusive** bounds, so replace `positiveDelta` (`P`) with `P - 1`:

```scala
// Before
RandomDateFeeder("createdAt", positiveDaysDelta = 30, negativeDaysDelta = 0)

// After
GeneratedFeeder.single(
  "createdAt",
  Faker.date.formatDateTime(Faker.date.offset(LocalDateTime.now(), 0, 29), "yyyy-MM-dd"),
)
```

- **When `P == 0 && N == 0`:** pass `Faker.date.offset(from, 0, 0, unit)` directly (avoids inverted `(0, -1)` bounds).
- **Zone-aware patterns (`z`, `XXX`, `VV`):** `formatDateTime` formats a `LocalDateTime` without zone info and throws `UnsupportedTemporalTypeException` on zone fields. Apply `.atZone(tz)` first:

```scala
Faker.date
  .offset(from, -N, P - 1, unit)
  .map(_.atZone(tz).format(DateTimeFormatter.ofPattern(pattern)))
```

From Java/Kotlin, use `FakerApi.dateOffset(from, min, max)` (whole days) or `FakerApi.dateOffset(from, min, max, unit)`.

### Migrating NFR-YAML (`assertionFromYaml`) to `OpenNfrAssertions`

| NFR-YAML key | OpenNFR `v0.8.0` predicate |
|---|---|
| `99 перцентиль времени выполнения` | `{metric: loadtest.request.duration, aggregation: p99, op: lt, unit: ms}` |
| `95 перцентиль времени выполнения` | `{metric: loadtest.request.duration, aggregation: p95, op: lt, unit: ms}` |
| `75 перцентиль времени выполнения` | `{metric: loadtest.request.duration, aggregation: p75, op: lt, unit: ms}` |
| `50 перцентиль времени выполнения` | `{metric: loadtest.request.duration, aggregation: p50, op: lt, unit: ms}` |
| `Максимальное время выполнения` | `{metric: loadtest.request.duration, aggregation: max, op: lt, unit: ms}` |
| `Процент ошибок` | `{bad: {error.type: "*"}, aggregation: rate, op: lt, unit: "%"}` |

| NFR-YAML scope | OpenNFR `v0.8.0` selector |
|---|---|
| `all` | `selector: {}` |
| `GET /test/email` | `selector: {loadtest.request.name: GET /test/email}` |
| `myGroup / GET /test/id` | `selector: {loadtest.group.name: [myGroup], loadtest.request.name: GET /test/id}` |
| `A / B / C` | `selector: {loadtest.group.name: [A, B], loadtest.request.name: C}` |
| `myGroup` (group only) | `selector: {loadtest.group.name: [myGroup]}` paired with `metric: loadtest.group.duration` |

- NFR-YAML uses strict `<` (`op: lt`).
- NFR-YAML skips unrecognized keys with a warning; `OpenNfrAssertions` refuses the entire document if any predicate is unrenderable, so split non-Gatling requirements into a separate file.
