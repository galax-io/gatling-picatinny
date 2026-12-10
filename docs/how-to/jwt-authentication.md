# How to Sign Requests with JWT

Use this guide when your Gatling scenario needs signed HMAC (`HS256`/`HS384`/`HS512`) or asymmetric (`RS256`, `ES256`, etc.) JWT tokens stored in the virtual-user session.

For full signatures and JMH benchmark measurements, see the [JWT Reference](../reference/jwt-templates-profile-transactions.md#jwt).

## Generate an HMAC-signed JWT from a payload template

Create a `JwtGeneratorBuilder` once at scenario or simulation initialization so Gatling EL expressions are compiled once per builder:

### Scala

```scala
import org.galaxio.gatling.utils.jwt._

val jwtGenerator = jwt("HS256", "my-secret")
  .defaultHeader
  .payloadFromResource("jwtTemplates/payload.json")
```

### Java

```java
import org.galaxio.gatling.javaapi.utils.Jwt;
import org.galaxio.gatling.utils.jwt.JwtGeneratorBuilder;

JwtGeneratorBuilder jwtGenerator = Jwt.jwt("HS256", "my-secret")
    .defaultHeader()
    .payloadFromResource("jwtTemplates/payload.json");
```

### Kotlin

```kotlin
import org.galaxio.gatling.javaapi.utils.Jwt

val jwtGenerator = Jwt.jwt("HS256", "my-secret")
    .defaultHeader()
    .payloadFromResource("jwtTemplates/payload.json")
```

Your `jwtTemplates/payload.json` resource can contain Gatling EL placeholders resolved from the virtual-user session at token generation time:

```json
{
  "userName": "#{randomString}",
  "date": "#{simpleDate}",
  "phone": "#{randomPhone}"
}
```

## Build registered and session-sourced claims with `ClaimsBuilder`

Use `ClaimsBuilder` when you want programmatic claims (`iss`, `sub`, `aud`, `exp`, `iat`, `nbf`, and custom claims).

Session claims preserve their runtime JSON type (numbers stay JSON numbers, booleans stay booleans, collections become arrays, maps become objects, strings stay strings). Force a specific JSON type with `.as[T]` in Scala or `.asString()` / `.asLong()` / `.asDouble()` / `.asBoolean()` / `.asJson()` / `.autoDetect()` in Java and Kotlin.

### Scala

```scala
import scala.concurrent.duration._
import org.galaxio.gatling.utils.jwt._

val jwtGenerator = jwt("HS256", secret)
  .defaultHeader
  .claims(
    ClaimsBuilder()
      .issuer("my-service")
      .subject("#{userId}")
      .audience("https://api.example.com")
      .expiresIn(5.minutes)
      .issuedAtNow
      .notBeforeNow
      .claim("role", "admin")
      .claimFromSession("tenantId", "#{tenantId}")
      .claimFromSession("numericId", "#{userId}").as[Long],
  )
```

### Java

```java
import java.time.Duration;
import org.galaxio.gatling.javaapi.utils.Jwt;
import org.galaxio.gatling.utils.jwt.JwtGeneratorBuilder;

JwtGeneratorBuilder jwtGenerator = Jwt.jwt("HS256", secret)
    .defaultHeader()
    .claims(
        Jwt.claims()
            .issuer("my-service")
            .subject("#{userId}")
            .audience("https://api.example.com")
            .expiresIn(Duration.ofMinutes(5))
            .issuedAtNow()
            .notBeforeNow()
            .claim("role", "admin")
            .claimFromSession("tenantId", "#{tenantId}").autoDetect()
            .claimFromSession("numericId", "#{userId}").asLong()
    );
```

### Kotlin

```kotlin
import java.time.Duration
import org.galaxio.gatling.javaapi.utils.Jwt

val jwtGenerator = Jwt.jwt("HS256", secret)
    .defaultHeader()
    .claims(
        Jwt.claims()
            .issuer("my-service")
            .subject("#{userId}")
            .audience("https://api.example.com")
            .expiresIn(Duration.ofMinutes(5))
            .issuedAtNow()
            .notBeforeNow()
            .claim("role", "admin")
            .claimFromSession("tenantId", "#{tenantId}").autoDetect()
            .claimFromSession("numericId", "#{userId}").asLong(),
    )
```

> **Java/Kotlin note:** `claimFromSession(name, el)` returns a `ClaimsBuilder.SessionClaim`. Scala applies an implicit conversion to `ClaimsBuilder`, whereas Java and Kotlin callers must terminate the call with `.autoDetect()`, `.asString()`, `.asLong()`, `.asDouble()`, `.asBoolean()`, or `.asJson()`.

## Merge a resource template with dynamic claims

Combine `.payloadFromResource(...)` (or `.payload(...)`) with `.claims(...)`. On key collision, `ClaimsBuilder` fields win:

```scala
val gen = jwt("HS256", secret)
  .defaultHeader
  .payloadFromResource("jwtTemplates/baseClaims.json")
  .claims(ClaimsBuilder().subject("#{userId}").expiresIn(5.minutes))
```

## Sign with an RSA or EC PEM key

Load PKCS#8 private keys (and X.509 public keys if needed) via `JwtKeys` (Scala) or `JwtKeysJ` (Java/Kotlin):

### Scala

```scala
import scala.concurrent.duration._
import org.galaxio.gatling.utils.jwt._

val privateKey = JwtKeys.rsaPrivateKeyFromResource("keys/private.pem")
val jwtGenerator = jwt("RS256", privateKey)
  .defaultHeader
  .claims(ClaimsBuilder().issuer("auth-service").expiresIn(1.hour))
```

### Java

```java
import java.security.PrivateKey;
import java.time.Duration;
import org.galaxio.gatling.javaapi.utils.Jwt;
import org.galaxio.gatling.javaapi.utils.JwtKeysJ;
import org.galaxio.gatling.utils.jwt.JwtGeneratorBuilder;

PrivateKey privateKey = JwtKeysJ.rsaPrivateKeyFromResource("keys/private.pem");
JwtGeneratorBuilder jwtGenerator = Jwt.jwt("RS256", privateKey)
    .defaultHeader()
    .claims(Jwt.claims().issuer("auth-service").expiresIn(Duration.ofHours(1)));
```

### Kotlin

```kotlin
import java.time.Duration
import org.galaxio.gatling.javaapi.utils.Jwt
import org.galaxio.gatling.javaapi.utils.JwtKeysJ

val privateKey = JwtKeysJ.rsaPrivateKeyFromResource("keys/private.pem")
val jwtGenerator = Jwt.jwt("RS256", privateKey)
    .defaultHeader()
    .claims(Jwt.claims().issuer("auth-service").expiresIn(Duration.ofHours(1)))
```

## Attach the token to HTTP requests

Store either a `Bearer <token>` header value or the raw token:

### Scala

```scala
// Bearer token stored under "Authorization" (or pass a custom key as 2nd arg)
.exec(_.setJwtAsBearer(jwtGenerator))
.exec(http("request").get("/api").header("Authorization", "#{Authorization}"))

// Raw token stored under "jwtToken"
.exec(_.setJwt(jwtGenerator, "jwtToken"))
.exec(addCookie(Cookie("JWT_TOKEN", "#{jwtToken}").withDomain(".example.com").withPath("/")))
```

### Java

```java
.exec(Jwt.setJwtAsBearer(jwtGenerator))
.exec(http("request").get("/api").header("Authorization", "#{Authorization}"))

// Or raw token:
.exec(Jwt.setJwt(jwtGenerator, "jwtToken"))
```

### Kotlin

```kotlin
.exec(Jwt.setJwtAsBearer(jwtGenerator))
.exec(http("request").get("/api").header("Authorization", "#{Authorization}"))

// Or raw token:
.exec(Jwt.setJwt(jwtGenerator, "jwtToken"))
```

## Avoid RS256 CPU bottlenecks in high-RPS loops

An HS256 token takes ~5 µs to sign, whereas a 2048-bit RS256 signature takes ~0.93 ms of CPU per token. Generate the token **once per virtual user** (or only when it expires) and reuse `#{Authorization}` / `#{jwtToken}` across requests instead of calling `setJwt` before every request:

```scala
val scn = scenario("API")
  .exec(_.setJwtAsBearer(jwtGenerator))
  .repeat(100) {
    exec(http("request").get("/api").header("Authorization", "#{Authorization}"))
  }
```
