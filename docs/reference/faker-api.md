# Faker API Reference

This reference documents `Generator[A]`, `Faker.*`, `FakerData`, model types, `FakerApi` (Java/Kotlin), and generator thread-safety characteristics.

## `Generator[A]` (`org.galaxio.gatling.feeders.faker.Generator`)

`Generator[A]` is a lazy generator that evaluates on `sample()` or when consumed by `GeneratedFeeder`.

### Instance Methods

| Method | Signature | Description |
|---|---|---|
| `sample()` | `def sample(): A` | Evaluates and returns one generated value |
| `map` | `def map[B](f: A => B): Generator[B]` | Transforms generated values lazily |
| `flatMap` | `def flatMap[B](f: A => Generator[B]): Generator[B]` | Chains dependent generators |
| `zip` | `def zip[B](other: Generator[B]): Generator[(A, B)]` | Combines two independent generators into a pair |
| `filter` / `withFilter` | `def filter(predicate: A => Boolean): Generator[A]` | Retries `sample()` until `predicate` returns `true` |

### Companion Constructors and Combinators

| Method | Signature | Description |
|---|---|---|
| `Generator.delay` | `delay[A](value: => A): Generator[A]` | Wraps a by-name expression |
| `Generator.const` | `const[A](value: A): Generator[A]` | Always returns `value` |
| `Generator.sequence` | `sequence[A](generators: Seq[Generator[A]]): Generator[Vector[A]]` | Samples each generator once into a `Vector` |
| `Generator.listOf` | `listOf[A](n: Int, generator: Generator[A]): Generator[Vector[A]]` | Samples `generator` `n` times (`n >= 0`) |
| `Generator.mapOf` | `mapOf[K, V](entries: (Generator[K], Generator[V])*): Generator[Map[K, V]]` | Samples key-value generator pairs into a `Map` |
| `Generator.tupleOf` | `tupleOf[A, B](ga, gb)` / `tupleOf[A, B, C](ga, gb, gc)` | Samples 2 or 3 independent generators into a tuple |

In Scala, 4-tuples `(Generator[A], Generator[B], Generator[C], Generator[D])` also expose `.mapN(f)` when `org.galaxio.gatling.feeders.faker.Faker._` (or `Faker.GeneratorTuple4Ops`) is imported.

## Model Types (`org.galaxio.gatling.feeders.faker`)

| Type | Values / Members | Notes |
|---|---|---|
| `Field[+A]` | `Field(name: String, generator: Generator[A])` | `name` must be non-empty |
| `Country` | `RU`, `AR`, `BR`, `US`, `GB`, `DE`, `FR`, `ES`, `IT`, `AE`, `JP`, `CN`, `IN`, `CA`, `AU`, `MX`, `Country.custom(iso2, displayName = "")` | 16 built-in countries |
| `Gender` | `Gender.Male` (`"male"`), `Gender.Female` (`"female"`), `Gender.Unspecified` (`"unspecified"`) | Used by `Faker.person` |
| `PhoneFormatMode` | `E164`, `National`, `International`, `TollFree` | Used by `Faker.phone` and `PhoneBuilder` |
| `Money` | `Money(amount: BigDecimal, currency: String)` | Exposes `javaAmount: java.math.BigDecimal` |
| `PhoneBuilder` | `.forCountry(c)`, `.withFormat(f)`, `.withCountryCode(cc)`, `.withAreaCodes(codes*)`, `.withLength(len)`, `.withTemplate(tmpl)`, `.build` | Fluent phone generator builder |

## Scala `Faker` Generator Catalog (`org.galaxio.gatling.feeders.faker.Faker`)

### `Faker.uuid` and `Faker.oneOf`

| Call | Return type | Notes |
|---|---|---|
| `Faker.uuid.value` | `Generator[java.util.UUID]` | Uses `UUID.randomUUID()` |
| `Faker.uuid.string` | `Generator[String]` | Canonical lowercase UUID string |
| `Faker.oneOf(items: Seq[A])` | `Generator[A]` | Requires non-empty sequence |
| `Faker.oneOf(first, second, rest*)` | `Generator[A]` | Varargs overload |

### `Faker.number`

| Call | Return type | Bounds / Notes |
|---|---|---|
| `Faker.number.int(min, max)` | `Generator[Int]` | Inclusive `[min, max]` |
| `Faker.number.long(min, max)` | `Generator[Long]` | Inclusive `[min, max]` |
| `Faker.number.double(min, max)` | `Generator[Double]` | Half-open `[min, max)` (per `ThreadLocalRandom` contract); returns `min` when `min == max` |
| `Faker.number.float(min, max)` | `Generator[Float]` | Mapped from `double(min.toDouble, max.toDouble).map(_.toFloat)` (returns `min` when `min == max`; IEEE 754 rounding can yield `max` when `min < max`) |
| `Faker.number.byte(min = Byte.MinValue, max = Byte.MaxValue)` | `Generator[Byte]` | Inclusive `[min, max]` |
| `Faker.number.short(min = Short.MinValue, max = Short.MaxValue)` | `Generator[Short]` | Inclusive `[min, max]` |
| `Faker.number.char(min = 'A', max = 'z')` | `Generator[Char]` | Inclusive `[min, max]` |
| `Faker.number.bigInt(min, max)` | `Generator[BigInt]` | Inclusive `[min, max]` |
| `Faker.number.bigDecimal(min, max, scale = 2)` | `Generator[BigDecimal]` | Inclusive at `scale` (`scale >= 0`) |
| `Faker.number.boolean` | `Generator[Boolean]` | Uniform boolean |
| `Faker.number.positiveInt` / `positiveLong` | `Generator[Int]` / `Generator[Long]` | `[1, MaxValue]` |
| `Faker.number.negativeInt` / `negativeLong` | `Generator[Int]` / `Generator[Long]` | `[MinValue, -1]` |
| `Faker.number.percentage` | `Generator[Int]` | Inclusive `[0, 100]` |

### `Faker.string`

| Call | Return type | Notes |
|---|---|---|
| `Faker.string.alphabetic(length)` | `Generator[String]` | ASCII letters `[A-Za-z]` |
| `Faker.string.alphanumeric(length)` | `Generator[String]` | ASCII `[A-Za-z0-9]` |
| `Faker.string.numeric(length)` | `Generator[String]` | Digits `[0-9]` |
| `Faker.string.hex(length)` | `Generator[String]` | Hex characters |
| `Faker.string.cyrillic(length)` | `Generator[String]` | Cyrillic characters |
| `Faker.string.fromAlphabet(alphabet, length)` | `Generator[String]` | Requires non-empty `alphabet` and `length > 0` |
| `Faker.string.lengthBetween(min, max, alphabet)` | `Generator[String]` | Inclusive length `[min, max]` |
| `Faker.string.matching(pattern)` | `Generator[String]` | Finite `Generex` / `dk.brics.automaton` regex; keeps one `Generex` per thread |

### `Faker.person`, `Faker.internet`, `Faker.location`, `Faker.localization`

| Group | Methods |
|---|---|
| `Faker.person` | `gender()`, `firstName(gender = Unspecified)`, `lastName()`, `prefix()`, `fullName(gender = Unspecified)`, `jobTitle()`, `companyEmailName()` |
| `Faker.internet` | `domain()`, `email(domain = "example.com")`, `email(name, domain)`, `username()`, `url(protocol = "https")`, `password(length = 16)`, `userAgent()`, `ipv4()`, `ipv6()` |
| `Faker.location` | `country()`, `countryCode()`, `city(country = Country.US)`, `streetName()`, `streetAddress(country = Country.US)`, `postalCode(country = Country.US)`, `latitude()`, `longitude()` |
| `Faker.localization` | `country()`, `currency(country)`, `languageCode(country)` |

### `Faker.date`

| Call | Return type | Notes |
|---|---|---|
| `Faker.date.today(zone = ZoneId.systemDefault())` | `Generator[LocalDate]` | Current date in `zone` |
| `Faker.date.now(zone = ZoneId.systemDefault())` | `Generator[LocalDateTime]` | Current date-time in `zone` |
| `Faker.date.between(from: LocalDate, to: LocalDate)` | `Generator[LocalDate]` | Inclusive `[from, to]` in whole days |
| `Faker.date.between(from: LocalDateTime, to: LocalDateTime)` | `Generator[LocalDateTime]` | Inclusive `[from, to]` in whole seconds |
| `Faker.date.past(days, from = LocalDate.now())` | `Generator[LocalDate]` | `[from - days, from]` |
| `Faker.date.future(days, from = LocalDate.now())` | `Generator[LocalDate]` | `[from, from + days]` |
| `Faker.date.offset(from: LocalDate, minDays, maxDays)` | `Generator[LocalDate]` | Inclusive `[minDays, maxDays]` |
| `Faker.date.offset(from: LocalDateTime, minOffset, maxOffset, unit = ChronoUnit.DAYS)` | `Generator[LocalDateTime]` | Inclusive `[minOffset, maxOffset]` in `unit` |
| `Faker.date.range(from, to, minLengthDays = 0, maxLengthDays = 30)` | `Generator[(LocalDate, LocalDate)]` | Pair `(start, end)` within `[from, to]` |
| `Faker.date.formatDate(localDate, pattern)` | `Generator[String]` | Formats `Generator[LocalDate]` with `DateTimeFormatter.ofPattern` |
| `Faker.date.formatDateTime(localDateTime, pattern)` | `Generator[String]` | Formats `Generator[LocalDateTime]` with `DateTimeFormatter.ofPattern` |

### `Faker.finance` and `Faker.commerce`

| Group | Call | Return type | Notes |
|---|---|---|---|
| `Faker.finance` | `pan(bins*)` | `Generator[String]` | Valid Luhn card number (optional BIN prefixes) |
| `Faker.finance` | `amount(min, max, scale = 2)` | `Generator[BigDecimal]` | Inclusive at `scale` |
| `Faker.finance` | `money(min, max, currency = "USD")` | `Generator[Money]` | `Money(amount, currency)` |
| `Faker.finance` | `currency()` | `Generator[String]` | From `FakerData.currencies` |
| `Faker.finance` | `accountNumber(length = 20)` | `Generator[String]` | Numeric string |
| `Faker.finance` | `bic()` | `Generator[String]` | 11-character BIC |
| `Faker.finance` | `iban(country = Country.DE)` | `Generator[String]` | Valid ISO 7064 Mod 97-10 IBAN via `iban4j` (structural `<ISO2>00<20 digits>` for non-IBAN countries) |
| `Faker.finance` | `ean13()` | `Generator[String]` | 13-digit EAN-13 with ISO check digit |
| `Faker.finance` | `isbn13()` | `Generator[String]` | 13-digit `978`/`979` ISBN-13 with check digit |
| `Faker.finance` | `isbn10()` | `Generator[String]` | 10-char ISBN-10 with mod-11 check digit (`0-9` or `X`) |
| `Faker.finance` | `transactionId(prefix = "txn")` | `Generator[String]` | `<prefix>-<18 alphanum>` |
| `Faker.commerce` | `productName()`, `category()`, `sku(prefix = "SKU")`, `orderId(prefix = "ord")`, `price(min = 1, max = 1000)` | `Generator[String]` / `Generator[Money]` | `price` returns `Money` in `"USD"` |

### `Faker.phone` and `Faker.passport`

| Call | Return type | Notes |
|---|---|---|
| `Faker.phone.mobile(country, format = PhoneFormatMode.E164)` | `Generator[String]` | Supports all 16 `Country` values |
| `Faker.phone.tollFree(country = Country.US)` | `Generator[String]` | Toll-free phone format |
| `Faker.phone.fromFormats(format, formats*)` | `Generator[String]` | Uses custom `PhoneFormat` values |
| `Faker.phone.builder` | `PhoneBuilder` | Fluent phone builder |
| `Faker.passport.ru()` | `Generator[String]` | Russian domestic passport |
| `Faker.passport.number(country)` | `Generator[String]` | Country-specific passport format |

### National, Vehicle, Device, Weather, and Lorem Generators

| Namespace | Methods | Validation / Format notes |
|---|---|---|
| `Faker.ru` | `inn.person()`, `inn.company()`, `kpp()`, `ogrn()`, `ogrnip()`, `snils()`, `licensePlate()` | Valid Russian checksums (`inn`, `ogrn`, `ogrnip`, `snils`); Cyrillic plate e.g. `А123ВС77` |
| `Faker.pl` | `pesel()` | Valid Polish PESEL via `io.github.viepovsky:pesel` |
| `Faker.se` | `personnummer()` | 10-digit `YYMMDDNNNC` with Luhn check digit (passes `dev.personnummer`) |
| `Faker.br` | `cpf(formatted = false)`, `cnpj(formatted = false)` | Uniform base digits `0..9` (leading zeros included) + 2 mod-11 check digits |
| `Faker.ar` | `dni(formatted = false)` | 8 digits (`DD.DDD.DDD` when formatted) |
| `Faker.es` | `nif()` | 8 digits + mod-23 check letter |
| `Faker.it` | `codiceFiscale()` | Valid 16-char Italian Codice Fiscale via `it.kamaladafrica:codice-fiscale` using real city registry |
| `Faker.de` | `steueridentifikationsnummer()` | 11-digit structural TIN (first digit `1..9`) |
| `Faker.us` | `ssn(formatted = true)` | `XXX-XX-XXXX` (or `XXXXXXXXX` when `formatted = false`); excludes area `000`, `666`, `900-999`, group `00`, and serial `0000` |
| `Faker.gb` | `nino()` | `AB123456C` (excludes disallowed prefixes and invalid letters) |
| `Faker.fr` | `nir()` | 15-digit NIR with `97 - (first13 % 97)` key |
| `Faker.vehicle` | `vin()` | 17-char ISO 3779 VIN (no `I`, `O`, `Q`) with mod-11 position-9 check digit via `vin-utils` |
| `Faker.device` | `imei()` | 15-digit IMEI with Luhn check digit |
| `Faker.weather` | `condition()`, `temperatureCelsius(min = -30.0, max = 45.0)`, `humidityPercent()`, `pressureHPa()` | `temperatureCelsius` rounded to 1 decimal place |
| `Faker.lorem` | `word()`, `words(count)`, `sentence(wordsCount = 8)` | Requires `count > 0` |

## `FakerData` Predefined Catalogs (`org.galaxio.gatling.feeders.faker.FakerData`)

| Catalog | Type |
|---|---|
| `maleFirstNames`, `femaleFirstNames`, `lastNames`, `personPrefixes`, `jobTitles` | `Vector[String]` |
| `domains`, `userAgents` | `Vector[String]` |
| `citiesByCountry` | `Map[Country, Vector[String]]` |
| `streetNames` | `Vector[String]` |
| `currencies`, `products`, `categories`, `weatherConditions`, `loremWords` | `Vector[String]` |
| `phoneFormatsByCountry` | `Map[Country, Seq[PhoneFormat]]` |

## Java and Kotlin `FakerApi` (`org.galaxio.gatling.javaapi.FakerApi`)

`FakerApi` exposes flat static methods for use with `Feeders.GeneratedFeeder` (`fromAlphabet`, `lengthBetween`, and `floatBetween` are not in the released `v1.31.0`; they ship in the next release):

| Category | Methods in `FakerApi` |
|---|---|
| Field & utility | `field(name, generator)`, `oneOfList(List<A>)` |
| UUID | `uuidString()`, `uuidValue()` |
| String | `alphabetic(len)`, `alphanumeric(len)`, `numeric(len)`, `hex(len)`, `cyrillic(len)`, `fromAlphabet(alphabet, len)`, `lengthBetween(min, max, alphabet)`, `matching(pattern)` |
| Number | `intBetween(min, max)`, `longBetween(min, max)`, `floatBetween(min, max)`, `doubleBetween(min, max)`, `booleanValue()` |
| Person & Internet | `firstName()`, `lastName()`, `fullName()`, `jobTitle()`, `email()`, `email(domain)`, `username()`, `url()`, `password(len)`, `ipv4()`, `ipv6()` |
| Phone & Location | `phoneMobile(country)`, `phoneMobile(country, format)`, `phoneTollFree()`, `phoneTollFree(country)`, `city(country)`, `postalCode(country)`, `latitude()`, `longitude()` |
| Date | `dateToday()`, `dateNow()`, `datePast(days)`, `dateFuture(days)`, `dateBetween(from, to)`, `dateOffset(from, min, max)`, `dateOffset(from, min, max, unit)`, `formatDate(gen, pattern)`, `formatDateTime(gen, pattern)` |
| Finance & Commerce | `pan()`, `pan(List<String>)`, `amount(min, max)`, `currency()`, `iban(country)`, `transactionId()`, `bic()`, `accountNumber(len)`, `productName()`, `category()`, `sku()`, `orderId()` |
| National IDs & Passport | `innPerson()`, `innCompany()`, `kpp()`, `ogrn()`, `ogrnip()`, `snils()`, `cpf()`, `cpf(formatted)`, `dni()`, `dni(formatted)`, `nif()`, `codiceFiscale()`, `steueridentifikationsnummer()`, `ssn()`, `ssn(formatted)`, `nino()`, `nir()`, `passportRu()`, `passportNumber(country)` |
| Lorem | `loremWord()`, `loremWords(count)`, `loremSentence(wordsCount)` |
| Constants | `countryRU()` .. `countryMX()`, `phoneFormatE164()`, `phoneFormatNational()`, `phoneFormatInternational()`, `phoneFormatTollFree()`, `genderMale()`, `genderFemale()`, `genderUnspecified()` |

## Thread Safety and Randomness Sources

All `Faker` generators are thread-safe and can be shared across all Gatling virtual users. Seed configuration is not exposed; output is non-deterministic across runs.

| Generator family | Underlying RNG / State |
|---|---|
| `number.*`, `br.*`, `ar.dni`, `es.nif`, `us.ssn`, `gb.nino`, `fr.nir`, `de.*`, `ru.inn.*`, `ru.kpp`, `ru.snils`, `oneOf`, `lorem.words`, `internet.ipv6` | `java.util.concurrent.ThreadLocalRandom` |
| `string.*` (except `matching` and `lengthBetween`), `internet.password`, `phone.*`, `finance.pan` (without `bins`) | Shared `scala.util.Random` |
| `string.lengthBetween`, `internet.email`, `finance.pan` (with `bins`), `passport.ru`, `ru.ogrn`, `ru.ogrnip` | Combination of `ThreadLocalRandom` and shared `scala.util.Random` |
| `string.matching` | `ThreadLocal` `com.mifmif.common.regex.Generex` |
| `uuid.*` | `java.util.UUID.randomUUID()` |
| `pl.pesel`, `finance.iban` | Third-party library RNGs (`finance.iban` non-IBAN fallback uses shared `scala.util.Random`) |
