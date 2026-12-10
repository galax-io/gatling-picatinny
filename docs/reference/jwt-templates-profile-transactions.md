# JWT, Templates, Profile & Transactions Reference

Complete reference for `jwt`, `templates`, `profile`, and `transactions`.

---

## JWT

- **Scala:** `org.galaxio.gatling.utils.jwt._` (`jwt`, `JwtGeneratorBuilder`, `ClaimsBuilder`, `ClaimTypeOf`, `JwtKeys`, `SigningKey`)
- **Java/Kotlin:** `org.galaxio.gatling.javaapi.utils.Jwt`, `org.galaxio.gatling.javaapi.utils.JwtKeysJ`

### Builder entry points

| Method | Signature | Description |
|---|---|---|
| `jwt(algorithm, secret)` | `(String, String) => JwtGeneratorBuilder` | HMAC signing (`HS256`, `HS384`, `HS512`) |
| `jwt(algorithm, privateKey)` | `(String, PrivateKey) => JwtGeneratorBuilder` | Asymmetric signing (`RS256`, `ES256`, etc.) |
| `Jwt.claims()` *(Java/Kotlin)* / `ClaimsBuilder()` *(Scala)* | `ClaimsBuilder` | Empty claims builder |

### `JwtGeneratorBuilder` methods

| Method | Behavior |
|---|---|
| `.defaultHeader` / `.defaultHeader()` | Sets `{"alg":"<algorithm>","typ":"JWT"}` |
| `.header(json)` / `.headerFromResource(path)` | Sets header JSON string or classpath resource (skips JSON syntax check if `#{` EL markers are present) |
| `.payload(json)` / `.payloadFromResource(path)` | Sets payload JSON string or classpath resource (supports Gatling EL `#{varName}`) |
| `.claims(builder: ClaimsBuilder)` | Attaches `ClaimsBuilder`; if combined with `payload`/`payloadFromResource`, merges JSON objects with `ClaimsBuilder` taking precedence |

### `ClaimsBuilder` methods

| Method | Behavior |
|---|---|
| `.issuer(iss)`, `.subject(sub)`, `.audience(aud)` | Sets `iss`, `sub`, `aud` (supports `#{varName}` EL expressions) |
| `.expiresIn(FiniteDuration)` / `.expiresIn(java.time.Duration)` | Sets `exp = now + duration` (epoch seconds) at generation time |
| `.issuedAtNow` / `.issuedAtNow()` | Sets `iat = now` (epoch seconds) at generation time |
| `.notBeforeNow` / `.notBeforeNow()` | Sets `nbf = now` (epoch seconds) at generation time |
| `.claim(name, String \| Long \| Boolean)` | Static custom claim |
| `.claimFromSession(name, el)` | Returns `SessionClaim`: chain `.as[T]` (`String`, `Long`, `Int`, `Double`, `Boolean`, `org.json4s.JValue`) in Scala, or `.asString()` / `.asLong()` / `.asDouble()` / `.asBoolean()` / `.asJson()` / `.autoDetect()` in Java/Kotlin. In Scala, bare `claimFromSession(...)` implicitly converts to `.autoDetect` |

### `JwtKeys` / `JwtKeysJ` PEM loaders

Formats: **PKCS#8** (private keys) and **X.509** (public keys), PEM-encoded.

- `rsaPrivateKeyFromResource(path)` / `rsaPrivateKeyFromFile(path)`
- `ecPrivateKeyFromResource(path)` / `ecPrivateKeyFromFile(path)`
- `rsaPublicKeyFromResource(path)` / `rsaPublicKeyFromFile(path)`
- `ecPublicKeyFromResource(path)` / `ecPublicKeyFromFile(path)`

### Session helpers

| Scala (`SessionAppender`) | Java/Kotlin (`Jwt.*`) | Behavior |
|---|---|---|
| `session.setJwt(gen, tokenName)` | `Jwt.setJwt(gen, tokenName)` | Encodes JWT and stores it under `tokenName`; throws `IllegalStateException` on EL/resolution failure |
| `session.setJwtAsBearer(gen, tokenName = "Authorization")` | `Jwt.setJwtAsBearer(gen)` / `Jwt.setJwtAsBearer(gen, tokenName)` | Encodes JWT and stores `"Bearer <token>"` under `tokenName` |

### Signing performance (`JwtBenchmark`)

Recorded in [`JwtBenchmark`](../../src/main/scala/org/galaxio/gatling/utils/jwt/JwtBenchmark.scala) (Apple M2 Pro, macOS 27.2, OpenJDK 17.0.10, JMH 1.37, `-bm avgt -tu ns -f 0 -wi 3 -i 5`):

| Benchmark method | Configuration | Mean time per token |
|---|---|---:|
| `hs256TokenStaticClaims` | HS256, static claims | `4.6 ± 0.1 µs` |
| `hs256TokenFiveElClaims` | HS256, 5 EL claims | `5.5 ± 0.8 µs` |
| `rs256TokenFiveElClaims` | RS256 (2048-bit), 5 EL claims | `927.0 ± 28.0 µs` |

Run locally with: `sbt "Jmh/run .*JwtBenchmark.*"`.

---

## Templates

- **Scala:** `org.galaxio.gatling.templates.{Syntax, HttpBodyExt, Templates}`
- **Java/Kotlin:** `org.galaxio.gatling.javaapi.TemplateSyntax`

### Scala DSL (`Syntax` & `HttpBodyExt`)

| Scala syntax | Java/Kotlin (`TemplateSyntax`) | JSON output | XML output |
|---|---|---|---|
| `"k" - "val"` | `field("k", "val")` | `"k": "val"` | `<k>val</k>` |
| `"k" - 42` | `field("k", 42)` *(also `long`, `double`, `boolean`)* | `"k": 42` | `<k>42</k>` |
| `"k" ~ "var"` | `sessionVar("k", "var")` | `"k": "#{var}"` | `<k>#{var}</k>` |
| `"k" ~ nonStrVar` *(Scala)* | — | `"k": #{nonStrVar}` *(unquoted)* | `<k>#{nonStrVar}</k>` |
| `"k"` *(implicit `strToField`)* | `sessionVar("k", "k")` | `"k": "#{k}"` | `<k>#{k}</k>` |
| `"k" - ("a" - 1)` / `obj(...)` | `fieldObj("k", field("a", 1))` | `"k": {"a": 1}` | `<k><a>1</a></k>` |
| `"k" > (1, 2)` / `arr(...)` | `fieldArr("k", 1, 2)` | `"k": [1,2]` | `<k><item>1</item><item>2</item></k>` |
| `"k" - nullVal` | `fieldNull("k")` | `"k": null` | `<k/>` |

Top-level serialization & helpers:
- `makeJson(fields*)`, `makeXml(fields*)`, `emptyJson` (`"{}"`), `emptyArr` (`"[]"`).
- Scala-only: `makeArrJson(vals)`, `makeXmlArray(vals)`, `HttpBodyExt`: `.jsonBody(fields*)` (sets `StringBody` + `.asJson`), `.xmlBody(fields*)` (sets `StringBody` + `.asXml`), `.body(str)` (raw `StringBody` with EL).
- Escaping: JSON escapes `"`, `\`, `\n`, `\r`, `\t`, `\b`, `\f`, and remaining C0 control characters (`\u00xx`); non-finite `Double`/`Float` (`NaN`, `±Infinity`) become `null` in JSON and empty element body in XML. XML escapes `&`, `<`, `>`, `"`, `'`.

### File templates (`Templates` trait, Scala-only)

- Mix in `org.galaxio.gatling.templates.Templates`.
- `postTemplate(templateName, targetUrl): HttpRequestBuilder` posts `ElFileBody("templates/<filename>")` where `templateName` is the filename without its extension.
- Throws `IllegalStateException` if `templates/` is missing on the classpath; throws `NoSuchElementException` if `templateName` is not found.

---

## Profile

### v2 YAML profile (`ProfileBuilderNew`)

- **Scala:** `org.galaxio.gatling.profile.ProfileBuilderNew` (`Yaml`, `OneProfile`, `Request`, `Params`, `Metadata`, `ProfileSpec`, `ProfileBuilderException`)
- **Java/Kotlin:** `org.galaxio.gatling.javaapi.profile.{ProfileBuilderNew, YamlBuilder, OneProfileBuilder}`

Required YAML envelope: `apiVersion`, `kind`, `metadata: {name, description}`, `spec: {profiles: [...]}`.
Each profile has `name`, `period`, `protocol`, `profile: List[Request]`.
Each request has `request`, `intensity` (parsed by `IntensityConverter`), optional `groups: List[String]`, and `params: {method, path, headers?, body?}`.

- `buildFromYaml(path)` resolves `path` relative to `user.dir` and rejects absolute paths or `..` traversal outside `user.dir` with `ProfileBuilderException`.
- Headers must match `Name: Value`; malformed headers throw `ProfileBuilderException`.
- `selectProfile(name).toRandomScenario` creates a `scenario(name).randomSwitch(...)` weighted proportionally by each request's `intensity`.

### Legacy v1 PureConfig profile (`ProfileBuilder`, Scala-only)

- `new ProfileBuilder[HttpProfileConfig].buildFromYaml(path)` / `.buildFromConf(path)` (requires `org.galaxio.gatling.profile.http._` and `pureconfig.generic.auto._`).
- `HttpRequestConfig` supports `method`: `GET`, `POST`, `PUT`, `DELETE`, `probability: Double`, `url: String`, `body: Option[String]`.

---

## Transactions

- **Scala:** `org.galaxio.gatling.transactions.Predef.{SimulationWithTransactions, TransactionsOps}`
- **Java/Kotlin:** `org.galaxio.gatling.javaapi.SimulationWithTransactions`, `org.galaxio.gatling.javaapi.Transactions`

| API | Language | Description |
|---|---|---|
| `SimulationWithTransactions` | Scala, Java, Kotlin | Base `Simulation` class that automatically registers `TransactionsProtocol` and supports `before()` / `after()` hooks |
| `.startTransaction(name)` | Scala (`ScenarioBuilder`) | Starts a named transaction using Gatling's monotonic clock |
| `.endTransaction(name)` / `.endTransaction(name, stopTime)` | Scala (`ScenarioBuilder`) | Ends a transaction using Gatling's clock or an explicit epoch-millis `stopTime` |
| `Transactions.startTransaction(name)` | Java, Kotlin | Returns a `ChainBuilder` starting `name` |
| `Transactions.endTransaction(name)` / `Transactions.endTransaction(name, long time)` | Java, Kotlin | Returns a `ChainBuilder` ending `name` |

**Configuration:** `galaxio.transactions.maxInFlight` (default `100000`, overridable in `simulation.conf` or via `-Dgalaxio.transactions.maxInFlight=...`) bounds the in-flight sent-but-unprocessed transaction queue; dropped events are logged once at termination under crash label `"transactions dropped"`.
