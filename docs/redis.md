# Redis

Gatling Picatinny provides Gatling scenario actions for Redis commands so
virtual users can read, update, and clean up test state during a simulation.
These actions aren't intended for load testing Redis itself.

## Import the Redis client pool

Import the Scala implicit operations or the Java and Kotlin wrapper class.

Scala:

```scala
import com.redis.RedisClientPool
import org.galaxio.gatling.redis.RedisActionBuilder._
```

Java:

```java
import org.galaxio.gatling.javaapi.redis.RedisClientPoolJava;
```

Kotlin:

```kotlin
import org.galaxio.gatling.javaapi.redis.RedisClientPoolJava
```

## Create a pool and execute commands

Instantiate a connection pool and chain Redis commands inside `exec(...)`.
`RedisClientPoolJava` accepts `(host, port)`, an
`io.gatling.javaapi.redis.RedisClientPool`, or a `com.redis.RedisClientPool`.

Scala:

```scala
val redisPool = new RedisClientPool("localhost", 6379)

val scn = scenario("Redis flow")
  .exec(redisPool.SET("user:#{id}", "active"))
  .exec(redisPool.GET("user:#{id}").saveAs("userStatus").requestName("redis-get-user"))
  .exec(redisPool.DEL("user:#{id}"))
```

Java:

```java
RedisClientPoolJava redisPool = new RedisClientPoolJava("localhost", 6379);

ChainBuilder chain = exec(redisPool.SET("user:#{id}", "active"))
    .exec(redisPool.GET("user:#{id}").saveAs("userStatus").requestName("redis-get-user"))
    .exec(redisPool.DEL("user:#{id}"));
```

Kotlin:

```kotlin
val redisPool = RedisClientPoolJava("localhost", 6379)

val chain = exec(redisPool.SET("user:#{id}", "active"))
    .exec(redisPool.GET("user:#{id}").saveAs("userStatus").requestName("redis-get-user"))
    .exec(redisPool.DEL("user:#{id}"))
```

<!-- prettier-ignore -->
> [!NOTE]
> Redis commands aren't recorded in Gatling request statistics by default.
> Chain `.requestName("name")` on any generic command to report its timing in
> Gatling stats, and `.saveAs("var")` to store the return value in the session.

## Supported commands

Gatling Picatinny supports 33 commands across 6 Redis categories. Keys, fields,
and values support Gatling EL expressions (`#{varName}`).

| Category | Commands |
|---|---|
| Strings | `GET`, `SET`, `GETSET`, `SETNX`, `SETEX`, `MGET`, `MSET`* |
| Counters | `INCR`, `INCRBY`, `DECR`, `DECRBY` |
| Hashes | `HGET`, `HSET`, `HDEL`, `HGETALL`, `HMSET`*, `HMGET` |
| Lists | `LPUSH`, `RPUSH`, `LPOP`, `RPOP`, `LRANGE`, `LLEN` |
| Sets | `SADD`, `SREM`, `SMEMBERS`, `SISMEMBER`, `SCARD` |
| Keys | `EXISTS`, `EXPIRE`, `TTL`, `KEYS`, `DEL` |

* `MSET` and `HMSET` are available only in the Scala API. Scala also provides
  typed numeric overloads `setExL`, `incrByL`, `decrByL`, `lRangeI`, and
  `expireI` taking `Expression[Long]` or `Expression[Int]`.

## Legacy builders and deprecated actions

`DEL`, `SADD`, and `SREM` on `RedisClientPool` and `RedisClientPoolJava` use
legacy action builders (`RedisDelActionBuilder`, `RedisSaddActionBuilder`, and
`RedisSremActionBuilder`) to preserve permissive per-key failure behavior and
don't expose `.saveAs(...)` or `.requestName(...)`.

<!-- prettier-ignore -->
> [!WARNING]
> The standalone action classes `RedisDelAction`, `RedisSaddAction`, and
> `RedisSremAction` are deprecated since `picatinny 0.x`. In custom Scala
> builders, use `GenericRedisActionBuilder` with `RedisCommand.Keys.Del`,
> `RedisCommand.Sets.SAdd`, and `RedisCommand.Sets.SRem` instead.

## Next steps

Combine Redis actions with session persistence or check deprecation notes:

- Persist and reload full Gatling session maps in [Storage](storage.md).
- Review deprecated Redis classes in [Migration guide](migration.md#deprecations).
