# Sign Requests with JWT Tokens

Use this guide when your scenarios must mint signed HMAC or asymmetric (RSA/EC) JWTs from static or session-scoped claims and attach them as cookies or `Authorization: Bearer` headers.

## Generate and Reuse a Token per Virtual User

Sign tokens once at scenario entry (or login) and reuse the session attribute across subsequent requests rather than re-signing on every request.

### HMAC (`HS256`) with Dynamic Claims

```scala
import io.gatling.core.Predef._
import io.gatling.http.Predef._
import org.galaxio.gatling.utils.jwt._
import scala.concurrent.duration._

val jwtGenerator = jwt("HS256", "my-secret")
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

val scn = scenario("API")
  .exec(_.setJwtAsBearer(jwtGenerator))
  .repeat(100) {
    exec(http("get-orders").get("/orders").header("Authorization", "#{Authorization}"))
  }
```

In Java and Kotlin, chain an explicit type terminal (`.autoDetect()`, `.asString()`, `.asLong()`, `.asDouble()`, `.asBoolean()`, or `.asJson()`) after every `claimFromSession(...)` call:

```java
import org.galaxio.gatling.javaapi.utils.Jwt;
import org.galaxio.gatling.utils.jwt.JwtGeneratorBuilder;
import java.time.Duration;

JwtGeneratorBuilder jwtGenerator = Jwt.jwt("HS256", "my-secret")
    .defaultHeader()
    .claims(Jwt.claims()
        .issuer("my-service")
        .subject("#{userId}")
        .audience("https://api.example.com")
        .expiresIn(Duration.ofMinutes(5))
        .issuedAtNow()
        .notBeforeNow()
        .claim("role", "admin")
        .claimFromSession("tenantId", "#{tenantId}").autoDetect()
        .claimFromSession("numericId", "#{userId}").asLong());
```

```kotlin
import org.galaxio.gatling.javaapi.utils.Jwt.*
import java.time.Duration

val jwtGenerator = jwt("HS256", "my-secret")
    .defaultHeader()
    .claims(claims()
        .issuer("my-service")
        .subject("#{userId}")
        .audience("https://api.example.com")
        .expiresIn(Duration.ofMinutes(5))
        .issuedAtNow()
        .notBeforeNow()
        .claim("role", "admin")
        .claimFromSession("tenantId", "#{tenantId}").autoDetect()
        .claimFromSession("numericId", "#{userId}").asLong())
```

### RSA / EC Signing (`RS256`, `ES256`)

Load a PKCS#8 PEM private key from resources or the filesystem:

```scala
val privateKey = JwtKeys.rsaPrivateKeyFromResource("keys/private.pem")
val rsaGen     = jwt("RS256", privateKey).defaultHeader
  .claims(ClaimsBuilder().issuer("auth-service").expiresIn(1.hour))
```

```java
PrivateKey privateKey = JwtKeysJ.rsaPrivateKeyFromResource("keys/private.pem");
JwtGeneratorBuilder rsaGen = Jwt.jwt("RS256", privateKey).defaultHeader()
    .claims(Jwt.claims().issuer("auth-service").expiresIn(Duration.ofHours(1)));
```

## Merge a Base JSON Payload Template with Dynamic Claims

Combine `payloadFromResource` (which supports `#{var}` Gatling EL placeholders) with `.claims(...)`; fields in `ClaimsBuilder` take precedence on key conflicts:

```scala
val gen = jwt("HS256", secret)
  .defaultHeader
  .payloadFromResource("jwtTemplates/baseClaims.json")
  .claims(ClaimsBuilder().subject("#{userId}").expiresIn(5.minutes))
```

## Store the Token in a Cookie or Custom Header

- **Store raw token and set a cookie:**

```scala
.exec(_.setJwt(jwtGenerator, "jwtToken"))
.exec(addCookie(Cookie("JWT_TOKEN", "#{jwtToken}").withDomain(".example.com").withPath("/")))
```

```java
.exec(Jwt.setJwt(jwtGenerator, "jwtToken"))
.exec(addCookie(Cookie("JWT_TOKEN", "#{jwtToken}").withDomain(".example.com").withPath("/")))
```

- **Store `"Bearer <token>"` under a custom session key:**

```scala
.exec(_.setJwtAsBearer(jwtGenerator, "X-Auth"))
.exec(http("request").get("/api").header("X-Auth", "#{X-Auth}"))
```

See the [JWT Reference](../reference/jwt.md) for all `JwtKeys` methods, `ClaimType` coercion rules, and measured RS256/HS256 latencies.
