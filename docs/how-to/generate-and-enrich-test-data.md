# Generate and Enrich Realistic Test Data

Use this guide when you need correlated synthetic user records, want to enrich an existing CSV feeder with generated fields, or need to feed secrets from HashiCorp Vault, environment variables, or an HTTP JSON endpoint.

## Generate Correlated Multi-Field User Records

When one field depends on another (for example, matching a user's full name to their gender and email local part), compose `Faker` generators with a `for` comprehension and wrap them in `GeneratedFeeder.records`:

```scala
import org.galaxio.gatling.feeders.faker._
import org.galaxio.gatling.feeders.faker.Predef._

val users = GeneratedFeeder.records {
  for {
    gender <- Faker.person.gender()
    name   <- Faker.person.fullName(gender)
    email  <- Faker.internet.email(name, "example.com")
    phone  <- Faker.phone.mobile(Country.RU, PhoneFormatMode.E164)
  } yield Map(
    "gender" -> gender.value,
    "name"   -> name,
    "email"  -> email,
    "phone"  -> phone,
  )
}
```

For independent fields in Java or Kotlin, combine `FakerApi` generators with `Feeders.GeneratedFeeder`:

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

## Enrich and Normalize a Gatling CSV Feeder

Keep using Gatling's native `csv(...)`, `jsonFile(...)`, or `jdbcFeeder(...)`, and chain Picatinny's feeder syntax (Scala) to normalize columns and attach per-record generated values:

```scala
import io.gatling.core.Predef._
import org.galaxio.gatling.feeders.faker._
import org.galaxio.gatling.feeders.faker.Predef._

val users = csv("users.csv").circular
  .renameKeys(Map("mail" -> "email"))
  .withDefaults("country" -> "US")
  .requireKeys("id", "email")
  .withGenerated(
    "traceId"     -> Faker.uuid.string,
    "runCurrency" -> Faker.localization.currency(Country.US),
  )
  .dropKeys("debugOnly")
```

## Turn an In-Memory Collection into a Feeder

Convert Scala collections directly into Gatling-compatible feeder sequences and apply Gatling's `.circular`, `.queue`, `.random`, or `.shuffle` strategy:

```scala
case class Tenant(id: String, host: String)

val tenants = List(Tenant("t1", "a.internal"), Tenant("t2", "b.internal"))
  .toFeeder(t => Map("tenantId" -> t.id, "tenantHost" -> t.host))
  .circular
```

## Load Credentials or Config Rows from Vault, Env, or HTTP

- **From HashiCorp Vault (AppRole):**

```scala
import org.galaxio.gatling.feeders._

val secrets = VaultFeeder(
  vaultUrl = "https://vault.example.org",
  secretPath = "secret/data/perf",
  roleId = sys.env("VAULT_ROLE_ID"),
  secretId = sys.env("VAULT_SECRET_ID"),
  keys = List("apiToken", "dbPass"),
)
```

In Java/Kotlin, call `Feeders.VaultFeeder(...)`, `Feeders.VaultFeederWithToken(...)`, or `Feeders.VaultFeederFromPaths(...)`.

- **From multiple Vault paths with explicit duplicate handling (Scala):**

```scala
val merged = VaultFeeder.fromPaths(
  vaultUrl = "https://vault.example.org",
  roleId = sys.env("VAULT_ROLE_ID"),
  secretId = sys.env("VAULT_SECRET_ID"),
  paths = List("secret/common" -> List("region"), "secret/service" -> List("apiToken")),
  onDuplicate = DuplicateKeyStrategy.LastWins,
)
```

- **From environment variables or a JSON endpoint (Scala):**

```scala
val envCreds = EnvFeeder.withPrefix("PERF_")
val apiData  = HttpJsonFeeder("https://config.internal/perf.json", List("tenantId", "tier"))
```

- **Split delimited strings inside existing records:**

```scala
val hosts = SeparatedValuesFeeder.csv("host", "h1.local,h2.local,h3.local")
```

See the [Feeders Reference](../reference/feeders.md) and [Faker API Reference](../reference/faker-api.md) for all methods, bounds, and Java/Kotlin equivalents.
