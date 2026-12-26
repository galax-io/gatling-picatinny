# Share Test State with Redis and SessionStorage

Use this guide when your scenarios need to read or write shared keys in Redis during execution, persist harvested session tokens across separate Gatling runs (Scala), or inject raw `Set-Cookie` payloads into Gatling's cookie jar.

## Read and Write Shared State in Redis Scenarios

1. Create a pool and import the Redis DSL:

```scala
import com.redis.RedisClientPool
import io.gatling.core.Predef._
import org.galaxio.gatling.redis.RedisActionBuilder._

val redisPool = new RedisClientPool("localhost", 6379)
```

```java
import org.galaxio.gatling.javaapi.redis.RedisClientPoolJava;

RedisClientPoolJava redisPool = new RedisClientPoolJava("localhost", 6379);
```

2. Chain commands in your scenario, adding `.saveAs(...)` to capture results and `.requestName(...)` if you want them tracked in Gatling statistics:

```scala
val scn = scenario("Redis workflow")
  .exec(redisPool.SET("session:#{userId}", "#{token}").requestName("redis-set-token"))
  .exec(redisPool.GET("session:#{userId}").saveAs("cachedToken").requestName("redis-get-token"))
```

In Scala, prefer `GenericRedisActionBuilder` with `RedisCommand.Keys.Del` / `RedisCommand.Sets.SAdd` / `RedisCommand.Sets.SRem` over `redisPool.DEL` / `SADD` / `SREM` (deprecated since `1.32.0`), which also lack `.saveAs(...)` and `.requestName(...)`.

## Persist Session Records Across Gatling Runs (Scala-only)

`SessionStorage` is available only in Scala.

### Phase 1: Collect and Persist Records

```scala
import io.gatling.core.Predef._
import io.gatling.http.Predef._
import org.galaxio.gatling.storage._

class HarvestTokens extends Simulation {
  val storage = SessionStorage(JsonFileBackend("target/users.json"))

  val login = scenario("login")
    .exec(http("login").post("/login").check(jsonPath("$.token").saveAs("token")))
    .exec(storage.save("userId", "token"))

  after {
    storage.backend.foreach(_.save(storage.toFeeder))
  }

  setUp(login.inject(atOnceUsers(50))).protocols(http.baseUrl("http://localhost:8080"))
}
```

Alternatively, persist inside a one-user follow-up scenario chained with `.andThen(...)`:

```scala
val persistOnce = scenario("persist").exec(storage.persist())

setUp(
  login.inject(atOnceUsers(50)).andThen(persistOnce.inject(atOnceUsers(1))),
)
```

For `JdbcStorageBackend` (which appends rows on `save`), call `backend.clear()` before saving new records if you want to replace earlier runs' data, and add the PostgreSQL JDBC driver to your build (PostgreSQL is the only supported database).

### Phase 2: Load and Feed Records in a Subsequent Simulation

Guard against an empty storage before building the feeder, because Gatling fails startup on empty feeders:

```scala
val previous = SessionStorage(JsonFileBackend("target/users.json")).load()
require(previous.size > 0, "No saved session records found; run HarvestTokens first")

val api = scenario("api")
  .feed(previous.toFeeder.circular)
  .exec(http("data").get("/data").header("Authorization", "Bearer #{token}"))
```

## Restore Cookies from Response Payloads into the Cookie Jar

When an authentication endpoint returns a cookie string in a JSON field rather than a `Set-Cookie` HTTP header, extract it and register it in Gatling's cookie jar with `restoreCookies`:

```scala
val cookieStorage = SessionStorage()

val roles = scenario("roles")
  .exec(http("login user").get("/login/user").check(jsonPath("$.cookie").saveAs("setCookie")))
  .exec(cookieStorage.restoreCookies("setCookie", "example.com"))
  .exec(http("user data").get("/user/data"))
  .exec(http("login admin").get("/login/admin").check(jsonPath("$.cookie").saveAs("setCookie")))
  .exec(cookieStorage.restoreCookies("setCookie", "example.com"))
  .exec(http("admin data").get("/admin/data"))
```

Subsequent requests to `example.com` automatically send the restored cookie; re-calling `restoreCookies` for the same cookie name overwrites it to switch roles. Avoid naming your own session attribute `"cookie"`, as `restoreCookies` leaves the loop item under that key.

See the [Redis and SessionStorage Reference](../reference/redis-and-storage.md) for all commands, backends, and error behavior.
