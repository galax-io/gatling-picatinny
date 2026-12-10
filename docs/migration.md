# Migration guide

This guide tracks consumer-visible behavioral changes, correctness fixes, and
deprecations across Gatling Picatinny releases from `v1.16.0` through
`v1.31.0`. For earlier releases, see
[GitHub Releases](https://github.com/galax-io/gatling-picatinny/releases).

## Upgrade matrix

Each entry describes the change kind and required action when upgrading. All
`1.x` releases preserve binary compatibility outside explicitly experimental
APIs such as [OpenNFR assertions](opennfr.md).

| Version | Focus | Kind | Action on upgrade |
|---|---|---|---|
| `v1.31.0` | `RandomDataGenerators` deprecations, JWT EL precompilation, `LocalDateTime` offset | Behavioral / Deprecation | Replace remaining `RandomDataGenerators` calls with `Faker.*`; no breaking API change |
| `v1.26.0` – `v1.27.0` | Experimental OpenNFR assertions and `v0.8.0` metric axis | Additive | Evaluate `OpenNfrAssertions.fromYaml` using `loadtest.request.duration` and `loadtest.group.duration` |
| `v1.24.0` – `v1.25.0` | `SeparatedValuesFeeder` cleanup and sbt 2 cross-build | Minor | No caller source change required (`GatlingConfiguration` implicit removed) |
| `v1.23.0` | Secret masking and SLF4J diagnostics | Behavioral | Add `logback.xml` for banner rendering; move custom sensitive terms to `additionalSensitiveKeys` |
| `v1.22.0` | Cookie jar restoration and exact decimal intensity | Behavioral | Drop manual `Cookie` headers after `restoreCookies`; verify decimal `intensity` values |
| `v1.21.0` | Feeders, generators, and JWT correctness | Correctness | Re-baseline tests pinned to previous buggy values |
| `v1.20.0` | Storage, JDBC, and Vault security hardening | Correctness | Backward-compatible; no code change required |
| `v1.19.0` | Template output escaping fixes | Correctness | Re-baseline snapshots of previously malformed rendered bodies |
| `v1.18.0` | Assertions correctness and NFR-YAML deprecation | Correctness / Deprecation | Re-check NFR assertions; plan migration off `assertionFromYaml` |
| `v1.16.0` | Transactions reliability | Correctness | Re-baseline transaction stats if asserted against prior behavior |

## Upgrade to `v1.23.0` and later

Version `1.23.0` moved banner and diagnostics output to SLF4J, removed the
bundled `logback.xml`, and switched secret masking from substring matching to
whole-word last-segment matching.

### Route banner and diagnostics through SLF4J

`Utility.banner(...)` and `Utility.diagnostics()` emit a single `INFO` event
under `org.galaxio.gatling.diagnostics` instead of printing to `stdout`.

1. Add the prefix-free `BANNER` appender configuration from
   [Logging and secret masking](logging.md#recommended-logbackxml-configuration)
   to your `src/test/resources/logback.xml`.
2. Toggle output using the `picatinny.startup.banner.enabled` (default `true`)
   and `picatinny.diagnostics.enabled` (default `false`) flags in
   `simulation.conf` or via `-D` flags rather than log levels.

### Update secret masking keys

Key redaction now matches the last path segment by whole words and structural
tails rather than arbitrary substrings.

Before (`<= 1.22.x`):

```hocon
tenant.secretariat = "value"   # masked by substring match on "secret"
db.passwordHash    = "value"   # missed
```

After (`1.23.0+`):

```hocon
picatinny.redaction {
  additionalSensitiveKeys = ["secretariat"]   # passwordHash is masked automatically
  replacement = "******"                      # optional
}
```

`SigningKey.toString` also returns `StringSecret(******)` or
`AsymmetricKey(******)`, and nested `Config` blocks log leaf by leaf.

## Upgrade to `v1.22.0` and later

Version `1.22.0` fixed cookie jar registration in `SessionStorage.restoreCookies`
and arbitrary-precision decimal parsing in `IntensityConverter`.

### Drop manual `Cookie` headers after `restoreCookies`

`restoreCookies(field, domain)` now registers parsed cookies in Gatling's
cookie jar for `domain` at path `/` in addition to setting session attributes.

Before (`<= 1.21.x`):

```scala
exec(restoreCookies("savedSetCookie", "example.com"))
  .exec(http("api").get("/data").header("Cookie", "#{sid}"))
```

After (`1.22.0+`):

```scala
exec(restoreCookies("savedSetCookie", "example.com"))
  .exec(http("api").get("/data"))
```

### Verify decimal `intensity` values

`IntensityConverter` parses full decimal values instead of truncating after one
fractional digit, and rejects malformed inputs such as `"1.2.3 rps"`. For
example, `intensity = "0.25 rps"` now injects `0.25 rps` rather than `0.2 rps`.

## Correctness releases (`v1.16.0` – `v1.21.0`)

Releases `v1.16.0` (transactions), `v1.18.0` (NFR-YAML assertions), `v1.19.0`
(template output), `v1.20.0` (storage, JDBC, and Vault), and `v1.21.0`
(feeders, generators, and JWT) fixed runtime bugs with no source or binary API
breaks. Update any unit tests that previously asserted the old buggy output.

## Deprecations

Per Gatling Picatinny's semantic versioning policy, deprecated APIs remain
functional across all `1.x` releases and are removed no earlier than `2.0.0`.
Deprecated members emit `@deprecated` (Scala) or `@Deprecated` (Java) compiler
warnings naming their replacements.

| Deprecated API | Deprecated since | Reason | Replacement |
|---|---|---|---|
| `Random*Feeder` family, `RegexFeeder`, and `RandomDataGenerators` helpers (`randomString`, `randomUUID`, `randomValue`, `randomDate`, national-ID helpers) | `faker-api` | Superseded by composable lazy `Generator[A]` values | `Faker.*` + `GeneratedFeeder` (Scala) or `FakerApi` + `GeneratedFeeder` (Java/Kotlin); see [Picatinny Faker API](faker-api.md) |
| `RedisDelAction`, `RedisSaddAction`, `RedisSremAction` | `picatinny 0.x` | Consolidated into generic action runner | `GenericRedisActionBuilder` with `RedisCommand.Keys.Del`, `RedisCommand.Sets.SAdd`, and `RedisCommand.Sets.SRem`; see [Redis](redis.md) |
| `assertionFromYaml` (Scala and Java) and `AssertionBuilderException` | `1.18.0` | Scheduled for replacement in `2.0.0+` | Evaluate [OpenNFR assertions](opennfr.md) (`OpenNfrAssertions.fromYaml`) |

### Migrate `RandomDataGenerators` helpers to `Faker`

Use this table to translate deprecated `RandomDataGenerators` calls to `Faker`
generators (wrap in `GeneratedFeeder` when building a feeder).

| Deprecated call | Faker replacement | Notes |
|---|---|---|
| `randomString(alphabet)(length)` | `Faker.string.fromAlphabet(alphabet, length)` | Identical validation and character distribution |
| `randomUUID` | `Faker.uuid.string` | Canonical lowercase UUID string |
| `randomValue[T]()` | `Faker.number.int(Int.MinValue, Int.MaxValue)` / `long` / `float(0f, 1f)` / `double(0.0, 1.0)` | — |
| `randomValue[T](max)` | `Faker.number.int(0, max - 1)` / `long(0L, max - 1)` / `float(0f, max)` / `double(0.0, max)` | `Faker.number.int`/`long` bounds are inclusive |
| `randomValue[T](min, max)` | `Faker.number.int(min, max - 1)` / `long(min, max - 1)` / `float(min, max)` / `double(min, max)` | Use `int(min, min)` when `min == max` |
| `randomPAN`, `randomOGRN`, `randomPSRNSP`, `randomKPP`, `randomNatITN`, `randomJurITN`, `randomSNILS`, `randomRusPassport` | `Faker.finance.pan`, `Faker.ru.ogrn`, `Faker.ru.ogrnip`, `Faker.ru.kpp`, `Faker.ru.inn.person`, `Faker.ru.inn.company`, `Faker.ru.snils`, `Faker.passport.ru` | Identical checksum and format rules |
| `randomDate(P, N, pattern, from, unit, tz)` | `Faker.date.formatDateTime(Faker.date.offset(from, -N, P - 1, unit), pattern)` | See `RandomDateFeeder` edge cases below |

For `randomValue[Float](max)` with a negative `max`, use
`Faker.number.float(max, 0f)`. Custom `RandomProvider[T]` instances translate to
`Generator.delay(provider.random(min, max))`.

### Migrate `RandomDateFeeder` to `Faker.date.offset`

`RandomDateFeeder` generates discrete whole-unit offsets `dateFrom.plus(k, unit)`
where `k` is drawn from `[-negativeDelta, positiveDelta)` (upper bound
exclusive). Use `Faker.date.offset` (inclusive bounds, so subtract `1` from
`positiveDelta`) rather than `Faker.date.between`:

```scala
// Before
RandomDateFeeder(name, P, N, pattern, from, unit, tz)

// After
GeneratedFeeder.single(
  name,
  Faker.date.formatDateTime(Faker.date.offset(from, -N, P - 1, unit), pattern),
)
```

Handle these two edge cases explicitly:

- **Zero deltas (`P == 0 && N == 0`):** Pass `(from, 0, 0, unit)` instead of
  `(from, 0, -1, unit)` to produce the deterministic base date.
- **Zone-aware patterns (`z`, `XXX`, `VV`):** `formatDateTime` formats a plain
  `LocalDateTime` and throws `UnsupportedTemporalTypeException` on zone fields.
  Apply `.atZone(tz)` before formatting:

  ```scala
  Faker.date
    .offset(from, -N, P - 1, unit)
    .map(_.atZone(tz).format(DateTimeFormatter.ofPattern(pattern)))
  ```

From Java and Kotlin, call `FakerApi.dateOffset(from, min, max)` or
`FakerApi.dateOffset(from, min, max, unit)`.

## Next steps

Continue configuring your simulation after upgrading:

- Check the full Faker catalog in [Picatinny Faker API](faker-api.md).
- Configure `logback.xml` and redaction rules in
  [Logging and secret masking](logging.md).
