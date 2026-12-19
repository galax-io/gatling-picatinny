# Deprecations Reference

Deprecated public symbols emit `@deprecated` (Scala) or `@Deprecated` (Java) compiler warnings. Per the project's versioning policy, deprecated APIs remain functional through the `1.x` line and are removed no earlier than `2.0.0+`.

## Assertions

| Deprecated symbol | Since | Replacement |
|---|---|---|
| `org.galaxio.gatling.assertions.AssertionsBuilder.assertionFromYaml` | `1.18.0` | `org.galaxio.gatling.assertions.opennfr.OpenNfrAssertions.fromYaml` (experimental, OpenNFR `v0.8.0`) |
| `org.galaxio.gatling.javaapi.Assertions.assertionFromYaml` | `1.18.0` | `org.galaxio.gatling.javaapi.OpenNfrAssertions.fromYaml` |
| `org.galaxio.gatling.javaapi.AssertionBuilderException` | `1.18.0` | `org.galaxio.gatling.assertions.opennfr.OpenNfrException` |

## Redis Actions

| Deprecated symbol | Since | Replacement |
|---|---|---|
| `org.galaxio.gatling.redis.RedisSaddAction` | `1.31.0` | `GenericRedisActionBuilder` with `RedisCommand.Sets.SAdd` |
| `org.galaxio.gatling.redis.RedisSremAction` | `1.31.0` | `GenericRedisActionBuilder` with `RedisCommand.Sets.SRem` |
| `org.galaxio.gatling.redis.RedisDelAction` | `1.31.0` | `GenericRedisActionBuilder` with `RedisCommand.Keys.Del` |
| `RedisClientPoolOps.{SADD, SREM, DEL}` / `Redis{Sadd,Srem,Del}ActionBuilder` | `1.31.0` | `GenericRedisActionBuilder` with `RedisCommand.{Sets.SAdd, Sets.SRem, Keys.Del}` |
| `org.galaxio.gatling.javaapi.redis.RedisClientPoolJava.{SADD, SREM, DEL}` | `1.31.0` | `RedisGenericActionBuilder` with `RedisCommand.{Sets.SAdd, Sets.SRem, Keys.Del}` |

## Profiles

| Deprecated symbol | Since | Replacement |
|---|---|---|
| `org.galaxio.gatling.profile.ProfileBuilder` | `1.31.0` | `org.galaxio.gatling.profile.ProfileBuilderNew` |

## Feeders (`org.galaxio.gatling.feeders` and `javaapi.Feeders`)

All `Random*Feeder` objects and `RegexFeeder` are deprecated (`since = "1.31.0"`). On the Java facade (`javaapi.Feeders`), every method below except `RandomDateRangeFeeder` carries `@Deprecated(since = "1.31.0")`:

| Deprecated feeder | Replacement (`Faker.*` with `GeneratedFeeder` / `FakerApi`) |
|---|---|
| `RandomUUIDFeeder` | `Faker.uuid.string` (`FakerApi.uuidString()`) |
| `RandomDigitFeeder` | `Faker.number.*` (`FakerApi.intBetween`, `longBetween`, `floatBetween`, `doubleBetween`) |
| `RandomStringFeeder` | `Faker.string.*` (`FakerApi.alphanumeric`, `alphabetic`, `numeric`, `hex`, `cyrillic`, `fromAlphabet`) |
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
| `RandomDateRangeFeeder` | Scala: `Faker.date.range` with `GeneratedFeeder.records` (Java facade replacement planned for `2.0.0`) |

## Data Generator Helpers (`org.galaxio.gatling.utils.RandomDataGenerators` and `javaapi.utils.RandomDataGenerators`)

Deprecated (`since = "1.31.0"`):

| Deprecated helper | Replacement | Notes |
|---|---|---|
| `randomString(alphabet)(length)` / `randomString(alphabet, n)` | `Faker.string.fromAlphabet(alphabet, length)` (`FakerApi.fromAlphabet`) | Same alphabet/length validation |
| `randomUUID` | `Faker.uuid.string` (`FakerApi.uuidString()`) | Canonical lowercase UUID string |
| `randomValue[T]()` / `randomDigit()` | `Faker.number.int` / `long` / `float` / `double` (`FakerApi.*Between`) | Full range for `Int`/`Long`; `[0, 1)` for `Float`/`Double` |
| `randomValue[T](max)` / `randomDigit(max)` | `Faker.number.int(0, max - 1)` / `long(0L, max - 1)` / `float(0f, max)` / `double(0.0, max)` | `randomValue` upper bound is exclusive; `Faker.number.int`/`long` are inclusive |
| `randomValue[T](min, max)` / `randomDigit(min, max)` | `Faker.number.int(min, max - 1)` / `long(min, max - 1)` / `float(min, max)` / `double(min, max)` | Use `int(min, min)` when `min == max` |
| `randomPAN(bins*)` | `Faker.finance.pan(bins*)` (`FakerApi.pan`) | Wrap in `GeneratedFeeder` for feeders |
| `randomOGRN()`, `randomPSRNSP()`, `randomKPP()`, `randomNatITN()`, `randomJurITN()`, `randomSNILS()`, `randomRusPassport()` | `Faker.ru.ogrn()`, `ogrnip()`, `kpp()`, `inn.person()`, `inn.company()`, `snils()`, `Faker.passport.ru()` (`FakerApi.*`) | Wrap in `GeneratedFeeder` for feeders |
| `randomDate(P, N, pattern, from, unit, tz)` | `Faker.date.offset(from, -N, P - 1, unit)` + formatting (`FakerApi.dateOffset` + `formatDateTime`) | For zone-aware patterns (`z`, `XXX`, `VV`), map `.atZone(tz).format(...)` before formatting |
| `randomDate(offset, pattern, from, unit, tz)` | `Faker.date.offset(from, 1, max(1, offset - 1), unit)` (for `offset > 0`) or `offset(from, min(-1, offset + 1), -1, unit)` (for `offset < 0`) | Followed by formatting |

## Planned `2.0.0` Changes Without a `1.x` Replacement

The following APIs are intentionally **not** annotated with `@deprecated` in `1.x` so builds compiled with `-Werror` do not fail without an in-version replacement:

- `SimulationWithTransactions` (Scala and Java): planned redesign onto Gatling group-based transactions in `2.0.0`.
- Optional module splits in `2.0.0`: Redis integration, JWT signing helpers, JDBC session storage, and external national-ID validation generators are planned to move into dedicated artifacts.
- `org.galaxio.gatling.javaapi.Feeders.RandomDateRangeFeeder`: Java `GeneratedFeeder.records` equivalent is planned for `2.0.0`.

Note: `CurrentDateFeeder`, `SequentialFeeder`, `CustomFeeder`, `VaultFeeder`, `EnvFeeder`, `HttpJsonFeeder`, `SeparatedValuesFeeder`, `RandomDataGenerators.currentDate`, `digitString`, `hexString`, `alphanumericString`, `lettersString` / `randomOnlyLettersString`, and `cyrillicString` / `randomCyrillicString` are not `@deprecated`.
