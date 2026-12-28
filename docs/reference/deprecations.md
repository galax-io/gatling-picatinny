# Deprecations Reference

Deprecated public symbols emit `@deprecated` (Scala) or `@Deprecated` (Java) compiler warnings. Per the project's versioning policy, deprecated APIs remain functional through the `1.x` line and are removed no earlier than `2.0.0+`.

All non-numeric `since` labels from earlier releases (`"faker-api"`, `"picatinny 0.x"`) were normalized to `"1.32.0"`.

The `1.32.0` deprecations below, the label normalization, and the `FakerApi` methods `fromAlphabet`, `floatBetween`, and `lengthBetween` are on `main` and ship in `v1.32.0`. The released `v1.31.0` does not have them.

## Assertions

| Deprecated symbol | Since | Replacement |
|---|---|---|
| `org.galaxio.gatling.assertions.AssertionsBuilder.assertionFromYaml` | `1.18.0` | `org.galaxio.gatling.assertions.opennfr.OpenNfrAssertions.fromYaml` (experimental, OpenNFR `v0.19.0`) |
| `org.galaxio.gatling.javaapi.Assertions.assertionFromYaml` | `1.18.0` | `org.galaxio.gatling.javaapi.OpenNfrAssertions.fromYaml` |
| `org.galaxio.gatling.javaapi.AssertionBuilderException` | `1.18.0` | `org.galaxio.gatling.assertions.opennfr.OpenNfrException` |

## Redis Actions (Scala)

| Deprecated symbol | Since | Replacement |
|---|---|---|
| `org.galaxio.gatling.redis.RedisSaddAction` | `1.32.0` | `GenericRedisActionBuilder` with `RedisCommand.Sets.SAdd` |
| `org.galaxio.gatling.redis.RedisSremAction` | `1.32.0` | `GenericRedisActionBuilder` with `RedisCommand.Sets.SRem` |
| `org.galaxio.gatling.redis.RedisDelAction` | `1.32.0` | `GenericRedisActionBuilder` with `RedisCommand.Keys.Del` |
| `org.galaxio.gatling.redis.RedisActionBuilder.RedisSaddActionBuilder` | `1.32.0` | `GenericRedisActionBuilder` with `RedisCommand.Sets.SAdd` |
| `org.galaxio.gatling.redis.RedisActionBuilder.RedisSremActionBuilder` | `1.32.0` | `GenericRedisActionBuilder` with `RedisCommand.Sets.SRem` |
| `org.galaxio.gatling.redis.RedisActionBuilder.RedisDelActionBuilder` | `1.32.0` | `GenericRedisActionBuilder` with `RedisCommand.Keys.Del` |
| `RedisClientPoolOps.SADD` | `1.32.0` | `GenericRedisActionBuilder` with `RedisCommand.Sets.SAdd` |
| `RedisClientPoolOps.SREM` | `1.32.0` | `GenericRedisActionBuilder` with `RedisCommand.Sets.SRem` |
| `RedisClientPoolOps.DEL` | `1.32.0` | `GenericRedisActionBuilder` with `RedisCommand.Keys.Del` |

Java `RedisClientPoolJava.{DEL, SREM, SADD}` are not `@Deprecated` in `1.x` because `RedisClientPoolJava` has no `1.x` replacement returning `RedisGenericActionBuilder` for those commands.

## Profiles (Scala)

| Deprecated symbol | Since | Replacement |
|---|---|---|
| `org.galaxio.gatling.profile.ProfileBuilder` | `1.32.0` | `org.galaxio.gatling.profile.ProfileBuilderNew` |
| `org.galaxio.gatling.profile.http.buildHttpProfileFromYaml` | `1.32.0` | `org.galaxio.gatling.profile.ProfileBuilderNew.buildFromYaml` |
| `org.galaxio.gatling.profile.http.buildHttpProfileFromConf` | `1.32.0` | `org.galaxio.gatling.profile.ProfileBuilderNew.buildFromYaml` |

## Feeders (`org.galaxio.gatling.feeders` and `javaapi.Feeders`)

All Scala `Random*Feeder` objects and `RegexFeeder`, and all corresponding Java `Feeders.Random*Feeder` and `Feeders.RegexFeeder` methods (except Java `Feeders.RandomDateRangeFeeder`), are deprecated (`since = "1.32.0"`):

| Deprecated feeder | Replacement (`Faker.*` with `GeneratedFeeder` / `FakerApi`) |
|---|---|
| `RandomUUIDFeeder` | `Faker.uuid.string` (`FakerApi.uuidString()`) |
| `RandomDigitFeeder` | `Faker.number.*` (`FakerApi.intBetween`, `longBetween`, `floatBetween`, `doubleBetween`) |
| `RandomStringFeeder` | `Faker.string.*` (`FakerApi.alphanumeric`, `FakerApi.fromAlphabet`) |
| `RandomRangeStringFeeder` | `Faker.string.lengthBetween` (`FakerApi.lengthBetween`) |
| `RegexFeeder` | `Faker.string.matching` (`FakerApi.matching`) |
| `RandomPhoneFeeder` | `Faker.phone.*` (`FakerApi.phoneMobile`, `phoneTollFree`) |
| `RandomPANFeeder` | `Faker.finance.pan` (`FakerApi.pan`) |
| `RandomNatITNFeeder` | `Faker.ru.inn.person` (`FakerApi.innPerson`) |
| `RandomJurITNFeeder` | `Faker.ru.inn.company` (`FakerApi.innCompany`) |
| `RandomKPPFeeder` | `Faker.ru.kpp` (`FakerApi.kpp`) |
| `RandomOGRNFeeder` | `Faker.ru.ogrn` (`FakerApi.ogrn`) |
| `RandomPSRNSPFeeder` | `Faker.ru.ogrnip` (`FakerApi.ogrnip`) |
| `RandomSNILSFeeder` | `Faker.ru.snils` (`FakerApi.snils`) |
| `RandomRusPassportFeeder` | `Faker.passport.ru` (`FakerApi.passportRu`) |
| `RandomDateFeeder(name, P, N, pattern, from, unit, tz)` | `Faker.date.offset(from, -N, P - 1, unit)` + `Faker.date.formatDateTime` (`FakerApi.dateOffset` + `formatDateTime`); use `offset(from, 0, 0, unit)` when `P == 0 && N == 0` |
| `RandomDateRangeFeeder` (Scala only) | `Faker.date.range` with `GeneratedFeeder.records` (Java `Feeders.RandomDateRangeFeeder` is not `@Deprecated` in `1.x`) |

## Data Generator Helpers (`utils.RandomDataGenerators` and `javaapi.utils.RandomDataGenerators`)

Deprecated (`since = "1.32.0"`):

| Deprecated helper | Replacement (`Faker.*` / `FakerApi.*`) | Notes |
|---|---|---|
| `randomString(alphabet)(length)` / Java `randomString(alphabet, n)` | `Faker.string.fromAlphabet(alphabet, length)` / `FakerApi.fromAlphabet(alphabet, n)` | Same alphabet/length validation |
| `randomUUID` / Java `randomUUID()` | `Faker.uuid.string` / `FakerApi.uuidString()` | Canonical lowercase UUID string |
| `randomValue[T]()` / Java `randomDigit()` (`int` only) | `Faker.number.int` / `long` / `float` / `double` (`FakerApi.intBetween`, `longBetween`, `floatBetween`, `doubleBetween`) | Full range for `Int`/`Long`; `[0, 1)` for `Float`/`Double` |
| `randomValue[T](max)` / Java `randomDigit(max)` | `Faker.number.int(0, max - 1)` / `long(0L, max - 1)` / `float(0f, max)` / `double(0.0, max)` | Upper bound of `randomValue` / `randomDigit` is exclusive; `Faker.number.int`/`long` are inclusive |
| `randomValue[T](min, max)` / Java `randomDigit(min, max)` | `Faker.number.int(min, max - 1)` / `long(min, max - 1)` / `float(min, max)` / `double(min, max)` | Use `int(min, min)` when `min == max` |
| `randomPAN(bins*)` / Java `randomPAN(List)` | `Faker.finance.pan(bins*)` / `FakerApi.pan(bins)` | Wrap in `GeneratedFeeder` for feeders |
| `randomOGRN()`, `randomPSRNSP()`, `randomKPP()`, `randomNatITN()`, `randomJurITN()`, `randomSNILS()`, `randomRusPassport()` | `Faker.ru.ogrn()`, `ogrnip()`, `kpp()`, `inn.person()`, `inn.company()`, `snils()`, `Faker.passport.ru()` (`FakerApi.*`) | Wrap in `GeneratedFeeder` for feeders |
| `randomDate(P, N, pattern, from, unit, tz)` | `Faker.date.offset(from, -N, P - 1, unit)` + formatting (`FakerApi.dateOffset` + `formatDateTime`) | For zone-aware patterns (`z`, `XXX`, `VV`), map `.atZone(tz).format(DateTimeFormatter.ofPattern(pattern))` instead of `formatDateTime` |
| `randomDate(offset, pattern, from, unit, tz)` / Java `randomDate(offset, ...)` | `Faker.date.offset(from, 1, max(1, offset - 1), unit)` (for `offset > 0`) or `offset(from, min(-1, offset + 1), -1, unit)` (for `offset < 0`) | Followed by formatting |

Note: `CurrentDateFeeder`, `SequentialFeeder`, `CustomFeeder`, `VaultFeeder`, `EnvFeeder`, `HttpJsonFeeder`, `SeparatedValuesFeeder`, `RandomDataGenerators.digitString`, `hexString`, `alphanumericString` (validates `length > 0`, throwing `IllegalArgumentException` otherwise), `lettersString` (Java `randomOnlyLettersString`), `cyrillicString` (Java `randomCyrillicString`), and `currentDate` are not `@deprecated`.

## Planned for 2.0.0 (Not Compiler-Deprecated in 1.x)

These APIs do not have a drop-in replacement in `1.x`, so they intentionally remain free of `@deprecated` / `@Deprecated` annotations to avoid breaking consumer builds compiled with `-Werror`:

- **`SimulationWithTransactions`** (Scala and Java) — replaced in `2.0.0` by group-based transactions on standard `Simulation`.
- **Java `RedisClientPoolJava.{DEL, SREM, SADD}`** — replaced in `2.0.0` by the async Lettuce-based Redis module.
- **Java `Feeders.RandomDateRangeFeeder`** — replaced in `2.0.0` once Java `FakerApi` exposes date-range and record helpers.
- **Optional module split in `2.0.0`** — Redis actions, JWT helpers, national-ID Faker generators (backed by external ID libraries), and `JdbcStorageBackend` are planned to move into dedicated optional artifacts in `2.0.0`.
