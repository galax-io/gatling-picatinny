# Feeders

Gatling Picatinny provides standard Gatling feeders built from lazy Faker
generators (`GeneratedFeeder`), external secret and config sources (`VaultFeeder`,
`EnvFeeder`, `HttpJsonFeeder`), separated-value parsers
(`SeparatedValuesFeeder`), and utility feeders (`SequentialFeeder`,
`CurrentDateFeeder`, `CustomFeeder`).

## Faker API feeders

For synthetic test data, use `Faker` (Scala) or `FakerApi` (Java and Kotlin)
with `GeneratedFeeder` to build lazy, composable `Feeder` instances.

Scala:

```scala
import org.galaxio.gatling.feeders.faker.Predef._
import org.galaxio.gatling.feeders.faker._

val users = GeneratedFeeder(
  "email"  -> Faker.internet.email(),
  "phone"  -> Faker.phone.mobile(Country.RU, PhoneFormatMode.E164),
  "inn"    -> Faker.ru.inn.person(),
  "amount" -> Faker.finance.amount(BigDecimal(100), BigDecimal(5000)),
)
```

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
```

Read the full generator catalog and feeder transformation syntax in
[Picatinny Faker API](faker-api.md).

## HashiCorp Vault feeder

`VaultFeeder` authenticates against HashiCorp Vault's v1 API (AppRole or static
token), reads secrets from a KV Secret Engine path, and emits a one-record
feeder containing the requested keys.

- `vaultUrl`: Vault server URL, for example `"https://vault.example.org"`
  (plaintext `http://` on non-loopback hosts logs a security warning).
- `secretPath`: Path to secret data within Vault, for example `"testing/data"`.
- `roleId` and `secretId`: AppRole credentials (or `vaultToken` with
  `withToken`).
- `keys`: List of keys to extract into the record.
- `timeoutInSeconds`: Optional connect and request timeout in seconds (defaults
  to `5`).

Scala:

```scala
import org.galaxio.gatling.feeders.{DuplicateKeyStrategy, VaultFeeder}

val vaultFeeder = VaultFeeder(vaultUrl, secretPath, roleId, secretId, keys)

val tokenFeeder = VaultFeeder.withToken(vaultUrl, secretPath, vaultToken, keys)

val multiPathFeeder = VaultFeeder.fromPaths(
  vaultUrl = vaultUrl,
  roleId = roleId,
  secretId = secretId,
  paths = List("secret/app" -> List("dbUser"), "secret/api" -> List("apiKey")),
  onDuplicate = DuplicateKeyStrategy.LastWins,
)
```

Java:

```java
import static org.galaxio.gatling.javaapi.Feeders.*;
import java.util.List;
import java.util.Map;

var vaultFeeder = VaultFeeder(vaultUrl, secretPath, roleId, secretId, keys);

var tokenFeeder = VaultFeederWithToken(vaultUrl, secretPath, vaultToken, keys);

var multiPathFeeder = VaultFeederFromPaths(
    vaultUrl,
    roleId,
    secretId,
    List.of(
        Map.entry("secret/app", List.of("dbUser")),
        Map.entry("secret/api", List.of("apiKey"))
    ),
    LAST_WINS
);
```

Kotlin:

```kotlin
import org.galaxio.gatling.javaapi.Feeders.*
import java.util.AbstractMap.SimpleEntry

val vaultFeeder = VaultFeeder(vaultUrl, secretPath, roleId, secretId, keys)

val tokenFeeder = VaultFeederWithToken(vaultUrl, secretPath, vaultToken, keys)

val multiPathFeeder = VaultFeederFromPaths(
    vaultUrl,
    roleId,
    secretId,
    listOf(
        SimpleEntry("secret/app", listOf("dbUser")),
        SimpleEntry("secret/api", listOf("apiKey")),
    ),
    LAST_WINS,
)
```

When merging multiple paths via `fromPaths`, choose a duplicate-key strategy:
`FailOnDuplicate` (`FAIL_ON_DUPLICATE`, default), `LastWins` (`LAST_WINS`), or
`FirstWins` (`FIRST_WINS`).

## Environment variable and HTTP JSON feeders

For CI/CD pipelines and lightweight test-data endpoints, Scala offers
`EnvFeeder` and `HttpJsonFeeder` to produce single-record feeders.

```scala
import org.galaxio.gatling.feeders.{EnvFeeder, HttpJsonFeeder}

val envFromKeys = EnvFeeder(List("PERF_USER", "PERF_REGION"), prefix = "PERF_")
val envByPrefix = EnvFeeder.withPrefix("PERF_")

val apiData = HttpJsonFeeder(
  url = "https://config.example.org/test-data",
  keys = List("tenantId", "featureFlag"),
  headers = Seq("Accept", "application/json"),
)
```

`EnvFeeder` omits missing variables and returns an empty sequence if none match.
`HttpJsonFeeder` extracts top-level JSON fields and converts non-string
primitives (`Int`, `Boolean`, `null`) to strings. Both `EnvFeeder` and
`HttpJsonFeeder` are Scala-only (`org.galaxio.gatling.feeders`).

## `SeparatedValuesFeeder`

`SeparatedValuesFeeder` splits a delimiter-separated `String`, `Seq[String]`, or
`Seq[Map[String, Any]]` into individual Gatling records and trims whitespace
around each token. Use `.csv`, `.ssv`, or `.tsv` for `,`, `;`, and `\t`
delimiters.

### Split a single `String`

Pass a parameter name, a delimited string, and a separator character.

Scala:

```scala
import org.galaxio.gatling.feeders.SeparatedValuesFeeder

val sourceString = "eu-west;us-east;ap-south"
val regions = SeparatedValuesFeeder("region", sourceString, ';')
// Vector(Map(region -> eu-west), Map(region -> us-east), Map(region -> ap-south))
```

Java:

```java
import static org.galaxio.gatling.javaapi.Feeders.SeparatedValuesFeeder;

String sourceString = "eu-west;us-east;ap-south";
var regions = SeparatedValuesFeeder.apply("region", sourceString, ';');
```

Kotlin:

```kotlin
import org.galaxio.gatling.javaapi.Feeders.SeparatedValuesFeeder

val sourceString = "eu-west;us-east;ap-south"
val regions = SeparatedValuesFeeder.apply("region", sourceString, ';')
```

### Split a sequence of strings

Pass a sequence of delimited strings to flatten all tokens under one key.

Scala:

```scala
val sourceSeq = Seq("1,two", "3,4")
val items = SeparatedValuesFeeder.csv("item", sourceSeq)
// Vector(Map(item -> 1), Map(item -> two), Map(item -> 3), Map(item -> 4))
```

Java:

```java
List<String> sourceList = Arrays.asList("1,two", "3,4");
var items = SeparatedValuesFeeder.csv("item", sourceList);
```

Kotlin:

```kotlin
val sourceList = listOf("1,two", "3,4")
val items = SeparatedValuesFeeder.csv("item", sourceList)
```

### Split a sequence of maps

Pass `Option[String]` (`Optional<String>` in Java and Kotlin) as an optional
prefix and a list of maps to split delimited values per map entry.

Scala:

```scala
val sourceMaps = Vector(
  Map("HOSTS" -> "host11,host12", "USERS" -> "user11"),
  Map("HOSTS" -> "host21,host22", "USERS" -> "user21,user22"),
)
val flattened = SeparatedValuesFeeder(None, sourceMaps, ',')
```

Java:

```java
List<Map<String, Object>> sourceMaps = Arrays.asList(
    Map.of("HOSTS", "host11,host12"),
    Map.of("USERS", "user21,user22")
);
var flattened = SeparatedValuesFeeder.apply(Optional.empty(), sourceMaps, ',');
```

Kotlin:

```kotlin
val sourceMaps = listOf(
    mapOf<String, Any>("HOSTS" to "host11,host12"),
    mapOf<String, Any>("USERS" to "user21,user22"),
)
val flattened = SeparatedValuesFeeder.apply(Optional.empty(), sourceMaps, ',')
```

## Sequence, date, and custom feeders

These non-deprecated utility feeders generate counters, current timestamps, and
arbitrary per-record expressions.

Scala:

```scala
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicInteger
import org.galaxio.gatling.feeders.{CurrentDateFeeder, CustomFeeder, SequentialFeeder}

val seqFeeder = SequentialFeeder("rowId", start = 1, step = 1)
val dateFeeder = CurrentDateFeeder("today", DateTimeFormatter.ISO_LOCAL_DATE)
val counter = new AtomicInteger(0)
val customFeeder = CustomFeeder("seq", counter.incrementAndGet())
```

Java and Kotlin provide `SequentialFeeder`, `CurrentDateFeeder`, and
`CustomFeeder` under `org.galaxio.gatling.javaapi.Feeders`.

## Legacy feeders (deprecated)

<!-- prettier-ignore -->
> [!WARNING]
> All `Random*Feeder` classes and `RegexFeeder` are deprecated in favor of the
> composable Faker API (`Faker.*` + `GeneratedFeeder`). Migrate new and existing
> simulations using [Picatinny Faker API](faker-api.md) and the
> [Migration guide](migration.md#deprecations).

The legacy `Random*Feeder` family (`RandomUUIDFeeder`, `RandomStringFeeder`,
`RandomRangeStringFeeder`, `RandomDigitFeeder`, `RandomDateFeeder`,
`RandomDateRangeFeeder`, `RandomPhoneFeeder`, `RandomPANFeeder`,
`RandomNatITNFeeder`, `RandomJurITNFeeder`, `RandomKPPFeeder`,
`RandomOGRNFeeder`, `RandomPSRNSPFeeder`, `RandomSNILSFeeder`,
`RandomRusPassportFeeder`, and `RegexFeeder`) remains available for backward
compatibility.

For phone numbers in new code, use `Faker.phone.mobile`, `Faker.phone.tollFree`,
`Faker.phone.fromFormats`, or `Faker.phone.builder` in
[Picatinny Faker API](faker-api.md) instead of `RandomPhoneFeeder` and
`PhoneFormatBuilder`.

## Next steps

Dive deeper into lazy generators and legacy feeder migration:

- Explore every generator and feeder combinator in
  [Picatinny Faker API](faker-api.md).
- Review exact legacy-to-Faker replacements in
  [Migration guide](migration.md#deprecations).
