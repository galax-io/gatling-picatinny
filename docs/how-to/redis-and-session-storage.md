# How to Use Redis Actions and Session Storage

Use this guide when you want virtual users to execute Redis commands as scenario steps, save session attributes across scenarios or separate runs, or restore captured `Set-Cookie` values into Gatling's cookie jar.

For the full 33-command table and backend error contracts, see the [Feeders, Storage & Redis Reference](../reference/feeders-storage-redis.md).

## Run Redis commands inside a Gatling scenario

Redis actions are designed for managing shared state during load tests (not for benchmarking Redis itself). By default, Redis steps are **not** counted in Gatling statistics unless you chain `.requestName("name")`.

### Scala

```scala
import com.redis.RedisClientPool
import io.gatling.core.Predef._
import org.galaxio.gatling.redis.RedisActionBuilder._

val redisPool = new RedisClientPool("localhost", 6379)

val scn = scenario("Redis flow")
  .exec(redisPool.SET("user:#{id}", "#{token}"))
  .exec(redisPool.GET("user:#{id}").saveAs("cachedToken").requestName("redis-get-token"))
  .exec(redisPool.INCR("requestCounter"))
```

### Java

```java
import org.galaxio.gatling.javaapi.redis.RedisClientPoolJava;
import static io.gatling.javaapi.core.CoreDsl.*;

RedisClientPoolJava redisPool = new RedisClientPoolJava("localhost", 6379);

var scn = scenario("Redis flow")
    .exec(redisPool.SET("user:#{id}", "#{token}"))
    .exec(redisPool.GET("user:#{id}").saveAs("cachedToken").requestName("redis-get-token"))
    .exec(redisPool.INCR("requestCounter"));
```

### Kotlin

```kotlin
import io.gatling.javaapi.core.CoreDsl.*
import org.galaxio.gatling.javaapi.redis.RedisClientPoolJava

val redisPool = RedisClientPoolJava("localhost", 6379)

val scn = scenario("Redis flow")
    .exec(redisPool.SET("user:#{id}", "#{token}"))
    .exec(redisPool.GET("user:#{id}").saveAs("cachedToken").requestName("redis-get-token"))
    .exec(redisPool.INCR("requestCounter"))
```

> **Legacy commands (`DEL`, `SADD`, `SREM`):** Calling `redisPool.DEL(...)`, `redisPool.SADD(...)`, or `redisPool.SREM(...)` uses legacy builders that do **not** support `.saveAs(...)` or `.requestName(...)`. In Scala, if you need `.saveAs` / `.requestName` for those commands, construct `GenericRedisActionBuilder` directly with `RedisCommand.Keys.Del`, `RedisCommand.Sets.SAdd`, or `RedisCommand.Sets.SRem`.

## Save and reuse session records across runs (`SessionStorage`)

`SessionStorage` is **Scala-only** (there is no Java or Kotlin facade).

### Step 1: Collect records in Run 1 and persist them

```scala
import io.gatling.core.Predef._
import io.gatling.http.Predef._
import org.galaxio.gatling.storage._

val storage = SessionStorage(JsonFileBackend("target/users.json"))

val login = scenario("login")
  .exec(http("login").post("/login").check(jsonPath("$.token").saveAs("token")))
  .exec(storage.save("userId", "token"))

val persistOnce = scenario("persist").exec(storage.persist())

setUp(
  login.inject(atOnceUsers(100)).andThen(persistOnce.inject(atOnceUsers(1))),
)
```

- Run `persist()` with **1 virtual user** (or use Gatling's `after { storage.backend.foreach(_.save(storage.toFeeder)) }`). Every virtual user that executes `persist()` writes all accumulated records to the backend (overwriting a file or Redis key, or appending rows in JDBC).
- Use `storage.save("key1", "key2")` to capture selected attributes, or `storage.saveAll` to capture the entire session attribute map.

### Step 2: Load and feed saved records in Run 2

```scala
val previous = SessionStorage(JsonFileBackend("target/users.json")).load()

require(previous.size > 0, "No stored records found; run the seed simulation first")

val api = scenario("api")
  .feed(previous.toFeeder.circular)
  .exec(http("data").get("/data").header("Authorization", "Bearer #{token}"))
```

Gatling rejects an empty feeder (`requirement failed: Feeder must not be empty`), so verify `previous.size > 0` before calling `.toFeeder`.

### Switch backends (`JsonFileBackend`, `RedisBackend`, `JdbcStorageBackend`)

- **JSON file:** `SessionStorage(JsonFileBackend("users.json"))`
- **Redis:** `SessionStorage(RedisBackend("localhost", port = 6379, storageKey = "gatling:auth:storage"))`
- **JDBC (PostgreSQL tested):**

```scala
val backend = JdbcStorageBackend(
  jdbcUrl = "jdbc:postgresql://localhost:5432/perf",
  tableName = "gatling_session_storage",
  username = "perf",
  password = sys.env("PERF_DB_PASSWORD"),
)
backend.clear() // remove rows from earlier runs before saving new ones
val storage = SessionStorage(backend)
```

Add the JDBC driver (such as `org.postgresql:postgresql`) to your own project dependencies — Picatinny does not ship JDBC drivers in its published artifact.

## Restore `Set-Cookie` strings into Gatling's cookie jar

When an endpoint returns cookies inside a JSON/header string rather than a standard `Set-Cookie` HTTP header, parse and register them with `restoreCookies(setCookieField, domain)`:

```scala
import io.gatling.core.Predef._
import io.gatling.http.Predef._
import org.galaxio.gatling.storage._

val cookieStorage = SessionStorage()

val roles = scenario("roles")
  .exec(http("login user").get("/login/user").check(jsonPath("$.cookie").saveAs("setCookie")))
  .exec(cookieStorage.restoreCookies("setCookie", "example.com"))
  .exec(http("user data").get("/user/data"))   // sends the restored cookie automatically
  .exec(http("login admin").get("/login/admin").check(jsonPath("$.cookie").saveAs("setCookie")))
  .exec(cookieStorage.restoreCookies("setCookie", "example.com"))
  .exec(http("admin data").get("/admin/data")) // overwrites the cookie for role switching
```

`restoreCookies` registers each cookie in Gatling's cookie jar for `domain` with path `/` and also keeps each cookie's `name -> value` as a session attribute. Note that after restoring at least one cookie, the session attribute `cookie` holds the last restored `{name, value}` map.
