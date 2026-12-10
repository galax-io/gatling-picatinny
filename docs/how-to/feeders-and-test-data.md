# How to Generate Test Data and Feeders

Use this guide when you need realistic synthetic records for Gatling scenarios, want to enrich existing CSV/JSON feeders, or need to pull secrets and seed values from HashiCorp Vault, HTTP endpoints, or environment variables.

For every generator signature and `FakerApi` Java/Kotlin parity table, see the [Faker API Reference](../reference/faker-api.md) and [Feeders, Storage & Redis Reference](../reference/feeders-storage-redis.md).

## Generate multi-field synthetic feeders (`Faker` + `GeneratedFeeder`)

`Faker.*` builds lazy `Generator[A]` descriptions that are evaluated only when sampled or pulled by Gatling.

### Scala

```scala
import org.galaxio.gatling.feeders.faker.Predef._
import org.galaxio.gatling.feeders.faker._

val users = GeneratedFeeder(
  "email"  -> Faker.internet.email(),
  "phone"  -> Faker.phone.mobile(Country.RU, PhoneFormatMode.E164),
  "inn"    -> Faker.ru.inn.person(),
  "amount" -> Faker.finance.amount(BigDecimal(100), BigDecimal(5000)),
)

val emails = Faker.internet.email().toFeeder("email") // Feeder[String]
```

### Java

```java
import java.util.Iterator;
import java.util.Map;

import static org.galaxio.gatling.javaapi.FakerApi.*;
import static org.galaxio.gatling.javaapi.Feeders.GeneratedFeeder;

Iterator<Map<String, Object>> users = GeneratedFeeder(
    field("email", email()),
    field("phone", phoneMobile(countryRU(), phoneFormatE164())),
    field("inn", innPerson()),
    field("amount", amount(100, 5000))
);

Iterator<Map<String, Object>> uuids = GeneratedFeeder("uuid", uuidString());
```

### Kotlin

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

## Build dependent fields inside a record (Scala)

When one field depends on another (for example, deriving a person's email from their generated name and gender), compose generators in a `for` comprehension and pass them to `GeneratedFeeder.records`:

```scala
import org.galaxio.gatling.feeders.faker.Predef._
import org.galaxio.gatling.feeders.faker._

val coherentUsers = GeneratedFeeder.records {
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

## Enrich and normalize existing Gatling feeders (Scala)

Keep using Gatling's native `csv`, `jsonFile`, and `jdbcFeeder`, then chain Picatinny feeder transformations from `org.galaxio.gatling.feeders.faker.Predef._`:

```scala
import io.gatling.core.Predef._
import org.galaxio.gatling.feeders.faker.Predef._
import org.galaxio.gatling.feeders.faker._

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

## Convert in-memory collections to Gatling feeders (Scala)

```scala
import org.galaxio.gatling.feeders.faker.Predef._

case class User(id: String, email: String)

val countries = List("RU", "AR", "BR").toFeeder("country").circular
val users = List(User("1", "a@example.com"))
  .toFeeder(u => Map("id" -> u.id, "email" -> u.email))
  .queue
val single = Map("tenant" -> "acme").toSingleRecordFeeder.circular
```

## Build custom generators from predefined `FakerData` catalogs (Scala)

```scala
import org.galaxio.gatling.feeders.faker._

val qaJobs = Faker.oneOf(FakerData.jobTitles.filter(_.contains("Engineer")))
val ruCity = Faker.oneOf(FakerData.citiesByCountry(Country.RU))
```

## Load secrets from HashiCorp Vault (`VaultFeeder`)

`VaultFeeder` authenticates against Vault v1 (`kv` Secret Engine) and returns a one-record feeder containing the requested keys. Non-loopback plaintext `http://` URLs log a security warning — use HTTPS outside localhost.

### Scala

```scala
import org.galaxio.gatling.feeders.{DuplicateKeyStrategy, VaultFeeder}

// AppRole authentication
val appRoleFeeder = VaultFeeder(
  vaultUrl = "https://vault.example.com",
  secretPath = "secret/testing/data",
  roleId = sys.env("VAULT_ROLE_ID"),
  secretId = sys.env("VAULT_SECRET_ID"),
  keys = List("dbUser", "dbPassword"),
  timeoutInSeconds = 10,
)

// Existing Vault token (e.g. CI)
val tokenFeeder = VaultFeeder.withToken(
  vaultUrl = "https://vault.example.com",
  secretPath = "secret/testing/data",
  vaultToken = sys.env("VAULT_TOKEN"),
  keys = List("apiKey"),
)

// Merge multiple paths with explicit duplicate-key handling
val mergedFeeder = VaultFeeder.fromPaths(
  vaultUrl = "https://vault.example.com",
  roleId = sys.env("VAULT_ROLE_ID"),
  secretId = sys.env("VAULT_SECRET_ID"),
  paths = List(
    "secret/common" -> List("region"),
    "secret/app"    -> List("apiKey"),
  ),
  onDuplicate = DuplicateKeyStrategy.FailOnDuplicate,
)
```

### Java / Kotlin

```java
import java.util.List;
import java.util.Map;
import static org.galaxio.gatling.javaapi.Feeders.*;

var vaultFeeder = VaultFeeder(
    "https://vault.example.com",
    "secret/testing/data",
    System.getenv("VAULT_ROLE_ID"),
    System.getenv("VAULT_SECRET_ID"),
    List.of("dbUser", "dbPassword")
);

var tokenFeeder = VaultFeederWithToken(
    "https://vault.example.com",
    "secret/testing/data",
    System.getenv("VAULT_TOKEN"),
    List.of("apiKey")
);

var mergedFeeder = VaultFeederFromPaths(
    "https://vault.example.com",
    System.getenv("VAULT_ROLE_ID"),
    System.getenv("VAULT_SECRET_ID"),
    List.of(Map.entry("secret/common", List.of("region")), Map.entry("secret/app", List.of("apiKey"))),
    FAIL_ON_DUPLICATE
);
```

## Read environment variables, HTTP JSON, separated values, or sequences

- **Environment variables (Scala):** `EnvFeeder(List("PERF_USER", "PERF_TOKEN"), prefix = "PERF_")` or `EnvFeeder.withPrefix("PERF_")` (strips the prefix from emitted keys).
- **HTTP JSON endpoint (Scala):** `HttpJsonFeeder("https://config.example.com/seed.json", List("tenantId", "region"), headers = Seq("Accept", "application/json"))`.
- **Separated strings/lists/maps:** `SeparatedValuesFeeder.csv("host", "h1,h2,h3")` (also `.ssv`, `.tsv`, and custom `char` delimiter; works from Scala `org.galaxio.gatling.feeders.SeparatedValuesFeeder` and Java/Kotlin `org.galaxio.gatling.javaapi.Feeders.SeparatedValuesFeeder`).
- **Counters, current timestamp, custom lambdas:** `SequentialFeeder("seq", start = 1, step = 1)`, `CurrentDateFeeder("ts", DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"))`, and `CustomFeeder("token", () => computeToken())`.
