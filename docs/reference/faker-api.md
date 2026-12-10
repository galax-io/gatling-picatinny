# Faker API Reference

Complete reference for Picatinny's composable data generation layer: `Faker`, `Generator`, `GeneratedFeeder`, `Syntax` / `Predef`, `FakerData`, `Country`, `PhoneBuilder`, and the Java/Kotlin `FakerApi` facade.

## Core imports

| Language | Imports |
|---|---|
| Scala | `import org.galaxio.gatling.feeders.faker._` and `import org.galaxio.gatling.feeders.faker.Predef._` |
| Java | `import static org.galaxio.gatling.javaapi.FakerApi.*;` and `import static org.galaxio.gatling.javaapi.Feeders.GeneratedFeeder;` |
| Kotlin | `import org.galaxio.gatling.javaapi.FakerApi.*` and `import org.galaxio.gatling.javaapi.Feeders.GeneratedFeeder` |

---

## `Generator[A]`

Package: `org.galaxio.gatling.feeders.faker.Generator`

| Member | Signature / behavior |
|---|---|
| `sample()` | Evaluates and returns one `A` |
| `map(f)` | Lazy transformation `A => B` |
| `flatMap(f)` | Dependent composition `A => Generator[B]` |
| `zip(other)` | Independent pair `Generator[(A, B)]` |
| `filter(p)` / `withFilter(p)` | Retry loop until `p` returns `true` (never terminates if unsatisfiable) |
| `Generator.delay(expr)` | By-name lazy generator |
| `Generator.const(value)` | Constant generator |
| `Generator.sequence(gens)` | `Seq[Generator[A]] => Generator[Vector[A]]` |
| `Generator.listOf(n, gen)` | `n >= 0` samples into `Generator[Vector[A]]` |
| `Generator.mapOf(entries*)` | `(Generator[K], Generator[V])* => Generator[Map[K, V]]` |
| `Generator.tupleOf(ga, gb)` / `(ga, gb, gc)` | Combines 2 or 3 independent generators |

---

## `GeneratedFeeder` & `Predef` / `Syntax`

### `GeneratedFeeder` (`org.galaxio.gatling.feeders.faker.GeneratedFeeder`)

| Method | Return type | Description |
|---|---|---|
| `GeneratedFeeder(fields: Field[_]*)` | `Feeder[Any]` | Infinite feeder from `name -> generator` pairs (requires >= 1 field) |
| `GeneratedFeeder.generated(fields*)` | `Feeder[Any]` | Alias for `apply` |
| `GeneratedFeeder.single(name, generator)` | `Feeder[A]` | Single-field typed feeder (requires non-empty `name`) |
| `GeneratedFeeder.records(generator)` | `Feeder[Any]` | Infinite feeder from `Generator[Map[String, Any]]` |
| `GeneratedFeeder.withGenerated(feeder, name, generator)` | `Feeder[Any]` | Enriches each record of an existing feeder with one field |
| `GeneratedFeeder.withGenerated(feeder, fields*)` | `Feeder[Any]` | Enriches each record with multiple fields |
| `GeneratedFeeder.recordsFrom(records)` | `IndexedSeq[Record[Any]]` | Materializes non-empty records for Gatling strategies (`.queue`, `.circular`, `.random`, `.shuffle`) |

Java/Kotlin (`org.galaxio.gatling.javaapi.Feeders`):
- `GeneratedFeeder(Field<?>... fields)` (use `FakerApi.field(name, generator)`)
- `GeneratedFeeder(String name, Generator<A> generator)` (single-field feeder)

### `Predef` / `Syntax` extensions (Scala)

Importing `org.galaxio.gatling.feeders.faker.Predef._` brings these implicit conversions into scope:

- **`"name" -> generator`** → `Field[A]`
- **`generator.toFeeder("name")`** → `Feeder[A]`
- **`Generator[LocalDate].format(pattern)`** / **`Generator[LocalDateTime].format(pattern)`** → `Generator[String]`
- **`Iterable[A].toFeeder("name")`** / **`Iterable[A].toFeeder(a => Map(...))`** → `IndexedSeq[Record[Any]]`
- **`Map[String, Any].toSingleRecordFeeder`** → `IndexedSeq[Record[Any]]`
- **On `Feeder[A]`:**
  - `.withGenerated(name, gen)` / `.withGenerated(fields*)`
  - `.rename(from, to)` / `.renameKeys(mapping: Map[String, String])`
  - `.prefixKeys(prefix)` / `.suffixKeys(suffix)`
  - `.dropKeys(keys*)` / `.selectKeys(keys*)`
  - `.withDefaults((key, value)*)`
  - `.requireKeys(keys*)` (throws `IllegalArgumentException` if any key is missing)
  - `.mapRecord(f: Map[String, Any] => Map[String, Any])`
  - `.takeRecords(n)` (`n >= 0`, returns `Vector[Map[String, Any]]`)

---

## `Faker` Generator Catalog (Scala)

### `Faker.uuid`
- `value: Generator[java.util.UUID]`
- `string: Generator[String]`

### `Faker.number`
- `int(min, max)` *(inclusive)*, `long(min, max)` *(inclusive)*
- `double(min, max)` *(returns `[min, max)` when `min < max`; `min` when `min == max`)*
- `float(min, max)` *(returns `[min, max)` via `double`)*
- `byte(min = Byte.MinValue, max = Byte.MaxValue)`, `short(min = Short.MinValue, max = Short.MaxValue)`, `char(min = 'A', max = 'z')`
- `bigInt(min, max)` *(inclusive)*, `bigDecimal(min, max, scale = 2)` *(inclusive at given scale)*
- `boolean: Generator[Boolean]`
- `positiveInt`, `positiveLong`, `negativeInt`, `negativeLong`, `percentage` (`0..100`)

### `Faker.string`
- `alphabetic(length)`, `alphanumeric(length)`, `numeric(length)`, `hex(length)`, `cyrillic(length)`
- `fromAlphabet(alphabet, length)`
- `lengthBetween(min, max, alphabet)`
- `matching(pattern)` — finite regex strings via thread-local `Generex` (`dk.brics.automaton` syntax; lookarounds/backreferences are rejected). Keep in a `val` and reuse.

### `Faker.person`
- `gender(): Generator[Gender]` (`Gender.Male`, `Gender.Female`, `Gender.Unspecified`)
- `firstName(gender = Gender.Unspecified)`, `lastName()`, `prefix()`, `fullName(gender = Gender.Unspecified)`
- `jobTitle()`, `companyEmailName()`

### `Faker.internet`
- `domain()`, `email(domain = "example.com")`, `email(name, domain)`, `username()`, `url(protocol = "https")`
- `password(length = 16)`, `userAgent()`, `ipv4()`, `ipv6()`

### `Faker.location` & `Faker.localization`
- `Faker.location`: `country(): Generator[Country]`, `countryCode()`, `city(country = Country.US)`, `streetName()`, `streetAddress(country = Country.US)`, `postalCode(country = Country.US)`, `latitude()` (`[-90.0, 90.0)`), `longitude()` (`[-180.0, 180.0)`)
- `Faker.localization`: `country()`, `currency(country)`, `languageCode(country)`

### `Faker.date`
- `today(zone = ZoneId.systemDefault()): Generator[LocalDate]`
- `now(zone = ZoneId.systemDefault()): Generator[LocalDateTime]`
- `between(from: LocalDate, to: LocalDate): Generator[LocalDate]` *(inclusive)*
- `between(from: LocalDateTime, to: LocalDateTime): Generator[LocalDateTime]` *(inclusive second granularity)*
- `past(days: Long, from: LocalDate = LocalDate.now())`, `future(days: Long, from: LocalDate = LocalDate.now())`
- `offset(from: LocalDate, minDays: Long, maxDays: Long): Generator[LocalDate]` *(inclusive)*
- `offset(from: LocalDateTime, minOffset: Long, maxOffset: Long, unit: TemporalUnit = ChronoUnit.DAYS): Generator[LocalDateTime]` *(inclusive)*
- `range(from: LocalDate, to: LocalDate, minLengthDays = 0L, maxLengthDays = 30L): Generator[(LocalDate, LocalDate)]`
- `formatDate(localDate, pattern)`, `formatDateTime(localDateTime, pattern)`

### `Faker.finance` & `Faker.commerce`
- `Faker.finance`: `pan(bins: String*)` *(Luhn-valid)*, `amount(min: BigDecimal, max: BigDecimal, scale = 2)`, `money(min, max, currency = "USD"): Generator[Money]`, `currency()`, `accountNumber(length = 20)`, `bic()`, `iban(country = Country.DE)` *(ISO 7064 Mod 97-10 via `iban4j`, or `<ISO2>00<digits>` for non-IBAN countries)*, `ean13()`, `isbn13()`, `isbn10()`, `transactionId(prefix = "txn")`
- `Faker.commerce`: `productName()`, `category()`, `sku(prefix = "SKU")`, `orderId(prefix = "ord")`, `price(min = 1, max = 1000): Generator[Money]`

> **`Money`:** `case class Money(amount: BigDecimal, currency: String)` with `.javaAmount: java.math.BigDecimal`.

### `Faker.phone` & `PhoneBuilder`
- `mobile(country: Country, format: PhoneFormatMode = PhoneFormatMode.E164)`
- `tollFree(country: Country = Country.US)`
- `fromFormats(format: PhoneFormatMode, formats: PhoneFormat*)`
- `builder: PhoneBuilder` — fluent methods: `.forCountry(c)`, `.withFormat(mode)`, `.withCountryCode(cc)`, `.withAreaCodes(codes*)`, `.withLength(len)`, `.withTemplate(tmpl)`, `.build`
- `PhoneFormatMode`: `E164`, `National`, `International`, `TollFree`
- Supported countries (16): `Country.RU`, `AR`, `BR`, `US`, `GB`, `DE`, `FR`, `ES`, `IT`, `AE`, `JP`, `CN`, `IN`, `CA`, `AU`, `MX` (plus `Country.custom(iso2, displayName)`).

### National, Passport, Vehicle, Device, Weather, and Lorem generators

| Object | Generators | Validation / format notes |
|---|---|---|
| `Faker.passport` | `ru()`, `number(country)` | `RU` delegates to `ru()`; `US` 9 digits; `BR` 8 alphanumeric; `AR`/others 9 alphanumeric |
| `Faker.ru` | `inn.person()`, `inn.company()`, `kpp()`, `ogrn()`, `ogrnip()`, `snils()`, `licensePlate()` | Valid Russian checksums; `licensePlate()` emits Cyrillic look-alike plate e.g. `А123ВС77` |
| `Faker.pl` | `pesel()` | Valid Polish PESEL via `io.github.viepovsky:pesel` |
| `Faker.se` | `personnummer()` | 10-digit `YYMMDDNNNC` with Luhn check digit (`001..999` serial) |
| `Faker.vehicle` | `vin()` | 17-char ISO 3779 VIN with `vin-utils` mod-11 position-9 check digit |
| `Faker.device` | `imei()` | 15-digit IMEI (14 digits + Luhn check digit) |
| `Faker.br` | `cpf(formatted = false)`, `cnpj(formatted = false)` | Uniform base digits (leading zeros allowed) + 2 mod-11 check digits |
| `Faker.ar` | `dni(formatted = false)` | 8-digit DNI (`DD.DDD.DDD` when formatted) |
| `Faker.es` | `nif()` | 8 digits + mod-23 check letter |
| `Faker.it` | `codiceFiscale()` | Valid 16-char Codice Fiscale via `it.kamaladafrica:codice-fiscale` city registry |
| `Faker.de` | `steueridentifikationsnummer()` | 11-digit structural TIN (starts with `1..9`) |
| `Faker.us` | `ssn(formatted = true)` | `XXX-XX-XXXX` (excludes areas `000`, `666`, `900..999`) |
| `Faker.gb` | `nino()` | `AB123456C` excluding disallowed UK prefixes/letters |
| `Faker.fr` | `nir()` | 15-digit French NIR with valid `97 - (base % 97)` key |
| `Faker.weather` | `condition()`, `temperatureCelsius(min = -30.0, max = 45.0)`, `humidityPercent()`, `pressureHPa()` | `pressureHPa` in `950..1050` |
| `Faker.lorem` | `word()`, `words(count)`, `sentence(wordsCount = 8)` | Space-separated lorem words |
| `Faker.oneOf` | `oneOf(items: Seq[A])`, `oneOf(first, second, rest*)` | Uniform choice from non-empty items |

---

## `FakerData` Catalogs (`org.galaxio.gatling.feeders.faker.FakerData`)

Public predefined datasets: `maleFirstNames`, `femaleFirstNames`, `lastNames`, `personPrefixes`, `jobTitles`, `domains`, `userAgents`, `citiesByCountry`, `streetNames`, `currencies`, `products`, `categories`, `weatherConditions`, `loremWords`, `phoneFormatsByCountry`.

---

## Java & Kotlin `FakerApi` Parity (`org.galaxio.gatling.javaapi.FakerApi`)

| Category | `FakerApi` static methods |
|---|---|
| Field & utility | `field(name, generator)`, `oneOfList(List<A>)` |
| UUID | `uuidString()`, `uuidValue()` |
| String | `alphabetic(len)`, `alphanumeric(len)`, `numeric(len)`, `hex(len)`, `cyrillic(len)`, `matching(pattern)` |
| Number | `intBetween(min, max)`, `longBetween(min, max)`, `doubleBetween(min, max)`, `booleanValue()` |
| Person | `firstName()`, `lastName()`, `fullName()`, `jobTitle()` |
| Internet | `email()`, `email(domain)`, `username()`, `url()`, `password(length)`, `ipv4()`, `ipv6()` |
| Phone | `phoneMobile(country)`, `phoneMobile(country, format)`, `phoneTollFree()`, `phoneTollFree(country)` |
| Location | `city(country)`, `postalCode(country)`, `latitude()`, `longitude()` |
| Date | `dateToday()`, `dateNow()`, `datePast(days)`, `dateFuture(days)`, `dateBetween(from, to)`, `dateOffset(from, min, max)`, `dateOffset(from, min, max, unit)`, `formatDate(gen, pattern)`, `formatDateTime(gen, pattern)` |
| Finance | `pan()`, `pan(List<String> bins)`, `amount(double min, double max)`, `currency()`, `iban(country)`, `transactionId()`, `bic()`, `accountNumber(length)` |
| Commerce | `productName()`, `category()`, `sku()`, `orderId()` |
| Russian IDs | `innPerson()`, `innCompany()`, `kpp()`, `ogrn()`, `ogrnip()`, `snils()` |
| Other national IDs | `cpf()`, `cpf(formatted)`, `dni()`, `dni(formatted)`, `nif()`, `codiceFiscale()`, `steueridentifikationsnummer()`, `ssn()`, `ssn(formatted)`, `nino()`, `nir()`, `passportRu()`, `passportNumber(country)` |
| Lorem | `loremWord()`, `loremWords(count)`, `loremSentence(wordsCount)` |
| Enum constants | `countryRU()` .. `countryMX()` (all 16), `phoneFormatE164()`, `phoneFormatNational()`, `phoneFormatInternational()`, `phoneFormatTollFree()`, `genderMale()`, `genderFemale()`, `genderUnspecified()` |

**Scala-only today (not on `FakerApi`):** `Faker.br.cnpj`, `Faker.pl.pesel`, `Faker.se.personnummer`, `Faker.vehicle.vin`, `Faker.device.imei`, `Faker.ru.licensePlate`, `Faker.finance.{ean13, isbn13, isbn10, money}`, `Faker.commerce.price`, `Faker.weather.*`, `Faker.localization.*`, `Faker.date.range`, `Faker.person.companyEmailName`, `Faker.string.{fromAlphabet, lengthBetween}`, `Faker.phone.{fromFormats, builder}`, and `FeederOps` / `IterableOps` / `MapOps` enrichment syntax.
