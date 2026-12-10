# JWT

Gatling Picatinny generates signed JSON Web Tokens (JWTs) using HMAC or
asymmetric keys, resolves Gatling EL expressions per virtual user, and stores
tokens or `Authorization: Bearer <token>` headers in the Gatling session.

## Import the JWT DSL

Import the JWT helpers for your language.

Scala:

```scala
import org.galaxio.gatling.utils.jwt._
```

Java:

```java
import org.galaxio.gatling.javaapi.utils.Jwt;
import org.galaxio.gatling.javaapi.utils.JwtKeysJ;
import org.galaxio.gatling.utils.jwt.ClaimsBuilder;
import org.galaxio.gatling.utils.jwt.JwtGeneratorBuilder;
```

Kotlin:

```kotlin
import org.galaxio.gatling.javaapi.utils.Jwt.*
import org.galaxio.gatling.javaapi.utils.JwtKeysJ
```

## Build a token from a payload template

Use `jwt(algorithm, secret)` with `.defaultHeader` and `.payloadFromResource`
or `.payload` when your token body comes from a JSON template containing
Gatling EL expressions (`#{varName}`).

Scala:

```scala
val jwtGenerator = jwt("HS256", jwtSecretToken)
  .defaultHeader
  .payloadFromResource("jwtTemplates/payload.json")
```

Java:

```java
JwtGeneratorBuilder jwtGenerator = Jwt.jwt("HS256", jwtSecretToken)
    .defaultHeader()
    .payloadFromResource("jwtTemplates/payload.json");
```

Kotlin:

```kotlin
val jwtGenerator = jwt("HS256", jwtSecretToken)
    .defaultHeader()
    .payloadFromResource("jwtTemplates/payload.json")
```

Payload templates support Gatling EL expressions such as:

```json
{
  "userName": "#{randomString}",
  "date": "#{simpleDate}",
  "phone": "#{randomPhone}"
}
```

Templates containing `#{` bypass static JSON syntax validation at builder
construction time and are evaluated against each virtual user's session when the
token is generated.

## Build standard and session claims with `ClaimsBuilder`

Use `ClaimsBuilder` (or `Jwt.claims()` in Java and Kotlin) to declare standard
registered claims (`iss`, `sub`, `aud`, `exp`, `iat`, `nbf`), static custom
claims, and session-derived claims.

Scala:

```scala
import scala.concurrent.duration._

val jwtGenerator = jwt("HS256", secret).defaultHeader
  .claims(
    ClaimsBuilder()
      .issuer("my-service")
      .subject("#{userId}")
      .audience("https://api.example.com")
      .expiresIn(5.minutes)
      .issuedAtNow
      .notBeforeNow
      .claim("role", "admin")
      .claimFromSession("tenantId", "#{tenantId}"),
  )
```

Java:

```java
import java.time.Duration;

JwtGeneratorBuilder jwtGenerator = Jwt.jwt("HS256", secret).defaultHeader()
    .claims(Jwt.claims()
        .issuer("my-service")
        .subject("#{userId}")
        .audience("https://api.example.com")
        .expiresIn(Duration.ofMinutes(5))
        .issuedAtNow()
        .notBeforeNow()
        .claim("role", "admin")
        .claimFromSession("tenantId", "#{tenantId}"));
```

Kotlin:

```kotlin
import java.time.Duration

val jwtGenerator = jwt("HS256", secret).defaultHeader()
    .claims(claims()
        .issuer("my-service")
        .subject("#{userId}")
        .audience("https://api.example.com")
        .expiresIn(Duration.ofMinutes(5))
        .issuedAtNow()
        .notBeforeNow()
        .claim("role", "admin")
        .claimFromSession("tenantId", "#{tenantId}"))
```

### Force JSON types on session claims

By default, `claimFromSession(name, el)` infers the JSON type from the runtime
session value (`Int`/`Long` to JSON number, `Boolean` to JSON boolean,
collections to JSON array, maps to JSON object, strings to JSON string). Chain
`.as[T]` in Scala or `.asString()` / `.asLong()` / `.asDouble()` /
`.asBoolean()` / `.asJson()` in Java and Kotlin to coerce the JSON type:

```scala
ClaimsBuilder()
  .claimFromSession("user_id", "#{user_id}").as[String]
  .claimFromSession("org_id", "#{org_id}").as[Long]
  .claimFromSession("scopes", "#{scopesJson}").as[org.json4s.JValue]
```

## Merge a base payload with `ClaimsBuilder`

When you combine `.payload(...)` or `.payloadFromResource(...)` with `.claims(...)`,
the resolved JSON objects are merged and `ClaimsBuilder` entries take
precedence on key conflicts.

```scala
val gen = jwt("HS256", secret).defaultHeader
  .payloadFromResource("jwtTemplates/baseClaims.json")
  .claims(ClaimsBuilder().subject("#{userId}").expiresIn(5.minutes))
```

## Sign tokens with RSA or EC keys

Load PEM-encoded PKCS#8 private keys (or X.509 public keys) using `JwtKeys` in
Scala or `JwtKeysJ` in Java and Kotlin.

Scala:

```scala
import scala.concurrent.duration._

val privateKey = JwtKeys.rsaPrivateKeyFromResource("keys/private.pem")
val jwtGenerator = jwt("RS256", privateKey).defaultHeader
  .claims(ClaimsBuilder().issuer("auth-service").expiresIn(1.hour))
```

Java:

```java
import java.security.PrivateKey;
import java.time.Duration;

PrivateKey privateKey = JwtKeysJ.rsaPrivateKeyFromResource("keys/private.pem");
JwtGeneratorBuilder jwtGenerator = Jwt.jwt("RS256", privateKey).defaultHeader()
    .claims(Jwt.claims().issuer("auth-service").expiresIn(Duration.ofHours(1)));
```

Kotlin:

```kotlin
import java.time.Duration

val privateKey = JwtKeysJ.rsaPrivateKeyFromResource("keys/private.pem")
val jwtGenerator = jwt("RS256", privateKey).defaultHeader()
    .claims(claims().issuer("auth-service").expiresIn(Duration.ofHours(1)))
```

Both `JwtKeys` and `JwtKeysJ` expose eight loaders:

- `rsaPrivateKeyFromResource` and `rsaPrivateKeyFromFile`
- `ecPrivateKeyFromResource` and `ecPrivateKeyFromFile`
- `rsaPublicKeyFromResource` and `rsaPublicKeyFromFile`
- `ecPublicKeyFromResource` and `ecPublicKeyFromFile`

`SigningKey.toString` returns `StringSecret(******)` or `AsymmetricKey(******)`
so key material doesn't leak in logs or stack traces.

## Customize headers and payloads

Use `.header(...)` or `.headerFromResource(...)` instead of `.defaultHeader`
when you need custom header claims.

```scala
jwt("HS256", secret)
  .header("""{"alg": "HS256", "typ": "JWT", "kid": "key-1"}""")
  .payload("""{"sub": "#{userId}", "scope": "api"}""")
```

## Attach tokens to sessions and requests

Call `setJwt` to store the raw token under a session key, or `setJwtAsBearer`
to store `"Bearer <token>"` under `"Authorization"` (or a custom key name).

Scala:

```scala
.exec(_.setJwt(jwtGenerator, "jwtToken"))
.exec(addCookie(Cookie("JWT_TOKEN", "#{jwtToken}").withDomain(".example.com").withPath("/")))

// Or as a Bearer header value:
.exec(_.setJwtAsBearer(jwtGenerator))
.exec(http("request").get("/api").header("Authorization", "#{Authorization}"))
```

Java:

```java
.exec(Jwt.setJwt(jwtGenerator, "jwtToken"))
.exec(addCookie(Cookie("JWT_TOKEN", "#{jwtToken}").withDomain(".example.com").withPath("/")))

// Or as a Bearer header value:
.exec(Jwt.setJwtAsBearer(jwtGenerator))
.exec(http("request").get("/api").header("Authorization", "#{Authorization}"))
```

Kotlin:

```kotlin
.exec(setJwt(jwtGenerator, "jwtToken"))
.exec(addCookie(Cookie("JWT_TOKEN", "#{jwtToken}").withDomain(".example.com").withPath("/")))

// Or as a Bearer header value:
.exec(setJwtAsBearer(jwtGenerator))
.exec(http("request").get("/api").header("Authorization", "#{Authorization}"))
```

To store the bearer string under a different session key, pass a second
argument such as `setJwtAsBearer(jwtGenerator, "X-Auth")`.

## Performance and token reuse

An RS256 signature with a 2048-bit key takes nearly 1 ms of CPU per token,
whereas an HS256 token takes about 5 microseconds. Generate a token once per
virtual user (for example, at scenario start or after login) and reuse
`#{jwtToken}` or `#{Authorization}` across subsequent requests instead of
calling `setJwt` before every request.

```scala
val scn = scenario("API")
  .exec(_.setJwtAsBearer(jwtGenerator))
  .repeat(100) {
    exec(http("request").get("/api").header("Authorization", "#{Authorization}"))
  }
```

### Measured token generation cost

The JMH benchmark
[`JwtBenchmark`](../src/main/scala/org/galaxio/gatling/utils/jwt/JwtBenchmark.scala)
recorded these averages on November 20, 2026 (Apple M2 Pro, macOS 27.2, OpenJDK
17.0.10, JMH 1.37, 3 warmup and 5 measurement iterations of 1 s, 1 thread; each
token uses the default header and 7 claims):

| Benchmark method | Token | Time per token |
|---|---|---:|
| `hs256TokenStaticClaims` | HS256, static claims | 4.6 +/- 0.1 us |
| `hs256TokenFiveElClaims` | HS256, five EL claims from session | 5.5 +/- 0.8 us |
| `rs256TokenFiveElClaims` | RS256, 2048-bit key, five EL claims | 927.0 +/- 28.0 us |

Run the benchmark locally with:

```bash
sbt "Jmh/run .*JwtBenchmark.*"
```

## Next steps

See how JWT authentication pairs with session persistence and examples:

- Persist or restore session cookies across requests in [Storage](storage.md).
- Inspect the end-to-end JWT setup in [Examples and testing](examples.md).
