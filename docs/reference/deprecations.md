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
| `org.galaxio.gatling.redis.RedisSaddAction` | `picatinny 0.x` | `GenericRedisActionBuilder` with `RedisCommand.Sets.SAdd` |
| `org.galaxio.gatling.redis.RedisSremAction` | `picatinny 0.x` | `GenericRedisActionBuilder` with `RedisCommand.Sets.SRem` |
| `org.galaxio.gatling.redis.RedisDelAction` | `picatinny 0.x` | `GenericRedisActionBuilder` with `RedisCommand.Keys.Del` |

## Feeders (`org.galaxio.gatling.feeders` and `javaapi.Feeders`)

All `Random*Feeder` objects and `RegexFeeder` are deprecated (`since = "faker-api"`):

| Deprecated feeder | Replacement (`Faker.*` with `GeneratedFeeder` / `FakerApi`) |
|---|---|
| `RandomUUIDFeeder` | `Faker.uuid.string` (`FakerApi.uuidString()`) |
| `RandomDigitFeeder` | `Faker.number.*` (`FakerApi.intBetween`, `longBetween`, `doubleBetween`) |
| `RandomStringFeeder` | `Faker.string.*` (`FakerApi.alphanumeric`, `alphabetic`, `numeric`, `hex`, `cyrillic`) |
| `RandomRangeStringFeeder` | `Faker.string.lengthBetween` |
| `RegexFeeder` (also `@Deprecated` in `Feeders.java`) | `Faker.string.matching` (`FakerApi.matching`) |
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
| `RandomDateRangeFeeder` | `Faker.date.range` with `GeneratedFeeder.records` |

## Data Generator Helpers (`org.galaxio.gatling.utils.RandomDataGenerators`)

Deprecated (`since = "faker-api"`):

| Deprecated helper | Replacement | Notes |
|---|---|---|
| `randomString(alphabet)(length)` | `Faker.string.fromAlphabet(alphabet, length)` | Same alphabet/length validation |
| `randomUUID` | `Faker.uuid.string` | Canonical lowercase UUID string |
| `randomValue[T]()` | `Faker.number.int` / `long` / `float` / `double` | Full range for `Int`/`Long`; `[0, 1)` for `Float`/`Double` |
| `randomValue[T](max)` | `Faker.number.int(0, max - 1)` / `long(0L, max - 1)` / `float(0f, max)` / `double(0.0, max)` | `randomValue` upper bound is exclusive; `Faker.number.int`/`long` are inclusive |
| `randomValue[T](min, max)` | `Faker.number.int(min, max - 1)` / `long(min, max - 1)` / `float(min, max)` / `double(min, max)` | Use `int(min, min)` when `min == max` |
| `randomPAN(bins*)` | `Faker.finance.pan(bins*)` | Wrap in `GeneratedFeeder` for feeders |
| `randomOGRN()`, `randomPSRNSP()`, `randomKPP()`, `randomNatITN()`, `randomJurITN()`, `randomSNILS()`, `randomRusPassport()` | `Faker.ru.ogrn()`, `ogrnip()`, `kpp()`, `inn.person()`, `inn.company()`, `snils()`, `Faker.passport.ru()` | Wrap in `GeneratedFeeder` for feeders |
| `randomDate(P, N, pattern, from, unit, tz)` | `Faker.date.offset(from, -N, P - 1, unit)` + formatting | For zone-aware patterns (`z`, `XXX`, `VV`), map `.atZone(tz).format(...)` before formatting |
| `randomDate(offset, pattern, from, unit, tz)` | `Faker.date.offset(from, 1, max(1, offset - 1), unit)` (for `offset > 0`) or `offset(from, min(-1, offset + 1), -1, unit)` (for `offset < 0`) | Followed by formatting |

Note: `CurrentDateFeeder`, `SequentialFeeder`, `CustomFeeder`, `VaultFeeder`, `EnvFeeder`, `HttpJsonFeeder`, `SeparatedValuesFeeder`, `RandomDataGenerators.currentDate`, and `ProfileBuilder` are not `@deprecated`.
