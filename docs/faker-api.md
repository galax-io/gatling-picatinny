# Picatinny Faker API

The Faker API (`Faker` in Scala, `FakerApi` in Java and Kotlin) provides lazy,
composable `Generator[A]` values that integrate with Gatling via
`GeneratedFeeder` and extension methods on existing Gatling feeders.

```scala
import org.galaxio.gatling.feeders.faker.Predef._
import org.galaxio.gatling.feeders.faker._
```

## Core concepts

Every method on `Faker.*` returns a lazy `Generator[A]` rather than an eager
value. Generation runs only when you call `.sample()` or when Gatling pulls the
next record from a feeder.

```scala
val email: Generator[String] = Faker.internet.email()
val sampled: String = email.sample()
```

Compose generators with `map`, `flatMap`, `zip`, and `filter`, or construct them
directly with `Generator.delay`, `Generator.const`, `Generator.sequence`,
`Generator.listOf`, `Generator.mapOf`, and `Generator.tupleOf`.

## Build feeders with `GeneratedFeeder`

Use `GeneratedFeeder` when a scenario needs generated session attributes.

```scala
val users = GeneratedFeeder(
  "email"  -> Faker.internet.email(),
  "phone"  -> Faker.phone.mobile(Country.RU, PhoneFormatMode.E164),
  "inn"    -> Faker.ru.inn.person(),
  "amount" -> Faker.finance.amount(BigDecimal(100), BigDecimal(5000)),
)
```

Feed those attributes into any Gatling scenario chain:

```scala
val scn = scenario("checkout")
  .feed(users)
  .exec(
    http("checkout")
      .post("/checkout")
      .body(StringBody("""{"email":"#{email}","phone":"#{phone}","amount":"#{amount}"}""")),
  )
```

Multi-field `GeneratedFeeder(...)` returns `Feeder[Any]` because Gatling
session records commonly mix strings, numbers, booleans, and dates. Single-field
feeders preserve their exact element type:

```scala
val emails = Faker.internet.email().toFeeder("email") // Feeder[String]
```

## Generate dependent fields

Use a `for` comprehension with `GeneratedFeeder.records` when one field depends
on another field in the same record.

```scala
val users = GeneratedFeeder.records {
  for {
    gender <- Faker.person.gender()
    name   <- Faker.person.fullName(gender)
    email  <- Faker.internet.email(name, "example.com")
  } yield Map(
    "gender" -> gender.value,
    "name"   -> name,
    "email"  -> email,
  )
}
```

## Enrich and transform existing Gatling feeders

Keep using Gatling's native `csv`, `jsonFile`, and `jdbcFeeder` sources and
enrich or normalize their records with `Syntax` extension methods.

```scala
val normalized = csv("users.csv").circular
  .withGenerated(
    "traceId"     -> Faker.uuid.string,
    "runCurrency" -> Faker.localization.currency(Country.US),
  )
  .renameKeys(Map("mail" -> "email"))
  .withDefaults("country" -> "US")
  .requireKeys("id", "email")
  .dropKeys("debugOnly")
```

Available feeder transformations in `Syntax` are `withGenerated`, `rename`,
`renameKeys`, `prefixKeys`, `suffixKeys`, `dropKeys`, `selectKeys`,
`withDefaults`, `requireKeys`, `mapRecord`, and `takeRecords`.

## Convert collections and maps to feeders

Convert in-memory Scala collections and maps directly into Gatling-compatible
feeder builders (`IndexedSeq[Record[Any]]`) so you can chain `.queue`,
`.circular`, `.random`, or `.shuffle`.

```scala
val countries = List("RU", "AR", "BR").toFeeder("country").circular

case class User(id: String, email: String)

val users = List(User("1", "alice@example.com"))
  .toFeeder(user => Map("id" -> user.id, "email" -> user.email))
  .queue

val singleRecord = Map("tenant" -> "acme", "tier" -> "pro").toSingleRecordFeeder
```

## Generator catalog

`Faker` organizes generators into domain namespaces.

| Namespace | Available generators |
|---|---|
| `Faker.uuid` | `value`, `string` |
| `Faker.number` | `int`, `long`, `double` (`[min, max)`), `float`, `byte`, `short`, `char`, `bigInt`, `bigDecimal`, `boolean`, `positiveInt`, `positiveLong`, `negativeInt`, `negativeLong`, `percentage` |
| `Faker.string` | `alphabetic`, `alphanumeric`, `numeric`, `hex`, `cyrillic`, `fromAlphabet`, `lengthBetween`, `matching` (regex via `Generex`) |
| `Faker.person` | `gender`, `firstName`, `lastName`, `prefix`, `fullName`, `jobTitle`, `companyEmailName` |
| `Faker.internet` | `domain`, `email`, `username`, `url`, `password`, `userAgent`, `ipv4`, `ipv6` |
| `Faker.location` | `country`, `countryCode`, `city`, `streetName`, `streetAddress`, `postalCode`, `latitude`, `longitude` |
| `Faker.localization` | `country`, `currency`, `languageCode` |
| `Faker.date` | `today`, `now`, `between`, `past`, `future`, `offset` (`LocalDate` days or `LocalDateTime` with any supported `TemporalUnit`), `range`, `formatDate`, `formatDateTime` |
| `Faker.finance` | `pan`, `amount`, `money`, `currency`, `accountNumber`, `bic`, `iban` (ISO 7064 Mod 97-10 via `iban4j`), `ean13`, `isbn13`, `isbn10`, `transactionId` |
| `Faker.commerce` | `productName`, `category`, `sku`, `orderId`, `price` |
| `Faker.phone` | `mobile`, `tollFree`, `fromFormats`, `builder` (`PhoneBuilder` for 16 built-in countries or custom templates) |
| `Faker.passport` | `ru`, `number` |
| `Faker.ru` | `inn.person`, `inn.company`, `kpp`, `ogrn`, `ogrnip`, `snils`, `licensePlate` |
| `Faker.br` | `cpf(formatted)`, `cnpj(formatted)` (uniform 0–9 base digits including leading zero + mod-11 check digits) |
| `Faker.ar` | `dni(formatted)` |
| `Faker.es` | `nif` (8 digits + check letter) |
| `Faker.it` | `codiceFiscale` (16-character code with valid control character via `codice-fiscale`) |
| `Faker.de` | `steueridentifikationsnummer` |
| `Faker.us` | `ssn(formatted)` |
| `Faker.gb` | `nino` |
| `Faker.fr` | `nir` (13 digits + mod-97 key) |
| `Faker.pl` | `pesel` (via `io.github.viepovsky:pesel`) |
| `Faker.se` | `personnummer` (Luhn check digit) |
| `Faker.vehicle` | `vin` (17-character ISO 3779 VIN with check digit via `vin-utils`) |
| `Faker.device` | `imei` (15 digits with Luhn check digit) |
| `Faker.weather` | `condition`, `temperatureCelsius`, `humidityPercent`, `pressureHPa` |
| `Faker.lorem` | `word`, `words`, `sentence` |
| `Faker.oneOf` | Pick one item uniformly from a `Seq[A]` or varargs |

All 16 built-in `Country` constants are `RU`, `AR`, `BR`, `US`, `GB`, `DE`,
`FR`, `ES`, `IT`, `AE`, `JP`, `CN`, `IN`, `CA`, `AU`, and `MX`. You can define
extra countries with `Country.custom(iso2, displayName)`.

## Randomness and thread safety

Generators are thread-safe so a single generator instance can serve every virtual
user concurrently. Most generators draw from `ThreadLocalRandom`. The remaining
generators use thread-safe sources:

- `Faker.string.*` (except `Faker.string.matching`) and dependent generators
  such as `Faker.internet.email`, `Faker.internet.password`, `Faker.phone.*`,
  `Faker.finance.pan`, `Faker.passport.ru`, `Faker.ru.ogrn`, and
  `Faker.ru.ogrnip` delegate to `scala.util.Random`.
- `Faker.uuid` uses `UUID.randomUUID()`.
- `Faker.string.matching` stores one `Generex` instance per thread in a
  `ThreadLocal`.
- `Faker.pl.pesel` and `Faker.finance.iban` use their underlying libraries'
  `java.util.Random` instances.

Because the Faker API exposes no seed parameter, generated output varies across
runs and isn't reproducible by seed.

## Predefined datasets in `FakerData`

`FakerData` exposes the built-in catalogs so you can build custom generators
without duplicating reference lists.

```scala
val qaJob = Faker.oneOf(FakerData.jobTitles.filter(_.contains("Engineer")))
val ruCity = Faker.oneOf(FakerData.citiesByCountry(Country.RU))
```

Available datasets include `maleFirstNames`, `femaleFirstNames`, `lastNames`,
`personPrefixes`, `jobTitles`, `domains`, `userAgents`, `citiesByCountry`,
`streetNames`, `currencies`, `products`, `categories`, `weatherConditions`,
`loremWords`, and `phoneFormatsByCountry`.

## Java and Kotlin (`FakerApi`)

`org.galaxio.gatling.javaapi.FakerApi` exposes flat static methods for Java and
Kotlin simulations without Scala `MODULE$` syntax.

Java:

```java
import static org.galaxio.gatling.javaapi.FakerApi.*;
import static org.galaxio.gatling.javaapi.Feeders.GeneratedFeeder;

var users = GeneratedFeeder(
    field("email", email()),
    field("phone", phoneMobile(countryRU(), phoneFormatE164())),
    field("inn", innPerson()),
    field("amount", amount(100, 5000))
);

var uuids = GeneratedFeeder("uuid", uuidString());
```

Kotlin:

```kotlin
import org.galaxio.gatling.javaapi.FakerApi.*
import org.galaxio.gatling.javaapi.Feeders.GeneratedFeeder

val users = GeneratedFeeder(
    field("email", email()),
    field("phone", phoneMobile(countryRU(), phoneFormatE164())),
    field("inn", innPerson()),
    field("amount", amount(100.0, 5000.0)),
)

val uuids = GeneratedFeeder("uuid", uuidString())
```

<!-- prettier-ignore -->
> [!NOTE]
> `FakerApi` currently covers UUIDs, strings (`alphabetic`, `alphanumeric`,
> `numeric`, `hex`, `cyrillic`, `matching`), numbers (`intBetween`,
> `longBetween`, `doubleBetween`, `booleanValue`), person, internet, phone,
> location, date (including `dateOffset`), finance (`pan`, `amount`, `currency`,
> `iban`, `transactionId`, `bic`, `accountNumber`), commerce (`productName`,
> `category`, `sku`, `orderId`), `ru.*` (except `licensePlate`), `cpf`, `dni`,
> `nif`, `codiceFiscale`, `steueridentifikationsnummer`, `ssn`, `nino`, `nir`,
> `passportRu`, `passportNumber`, `lorem*`, `oneOfList`, and all `Country`,
> `PhoneFormatMode`, and `Gender` constants. Scala-only additions (`br.cnpj`,
> `pl.pesel`, `se.personnummer`, `vehicle.vin`, `device.imei`, `ru.licensePlate`,
> `finance.ean13`/`isbn13`/`isbn10`, `weather.*`, and `FeederOps` extensions)
> live on `Faker` and `Syntax`.

## Migrate from legacy feeders

Replace deprecated `Random*Feeder` calls with `GeneratedFeeder` and `Faker.*`.

```scala
// Before
RandomStringFeeder("name", 10)
RandomNatITNFeeder("inn")
RandomDateFeeder("createdAt", 30, 0)

// After
GeneratedFeeder.single("name", Faker.string.alphanumeric(10))
GeneratedFeeder.single("inn", Faker.ru.inn.person())
GeneratedFeeder.single(
  "createdAt",
  Faker.date.formatDateTime(
    Faker.date.offset(LocalDateTime.now(), 0, 29),
    "yyyy-MM-dd",
  ),
)
```

Notice that `RandomDateFeeder`'s upper delta is exclusive (`30` means `0..29`
whole steps), while `Faker.date.offset` has inclusive bounds (`0, 29`).

## Next steps

Explore migration mappings and external feeder sources:

- Review all legacy-to-Faker mappings (including `RandomDataGenerators`) in
  [Migration guide](migration.md#deprecations).
- Combine Faker generators with external sources in [Feeders](feeders.md).
