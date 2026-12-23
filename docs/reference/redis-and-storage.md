# Redis and SessionStorage Reference

This reference documents Picatinny's Redis Gatling action builders and the Scala-only `SessionStorage` persistence and cookie-restoration API.

## Redis Scenario Actions

### Packages and Pool Types

| Language | Imports | Pool construction |
|---|---|---|
| Scala | `com.redis.RedisClientPool`, `org.galaxio.gatling.redis.RedisActionBuilder._` | `new RedisClientPool("localhost", 6379)` |
| Java / Kotlin | `org.galaxio.gatling.javaapi.redis.RedisClientPoolJava` | `new RedisClientPoolJava("localhost", 6379)` (or wrap `io.gatling.javaapi.redis.RedisClientPool` or `com.redis.RedisClientPool`) |

### `GenericRedisActionBuilder` / `RedisGenericActionBuilder`

All non-legacy Redis commands return `GenericRedisActionBuilder` (Scala) or `RedisGenericActionBuilder` (Java/Kotlin):

| Method | Signature | Behavior |
|---|---|---|
| `saveAs` | `saveAs(variable: String)` | Stores the Redis command return value in the Gatling session under `variable` |
| `requestName` | `requestName(name: String)` | Records request execution and duration in Gatling statistics under `name` (commands are unlogged by default) |

### Supported Commands

All keys, fields, and values support Gatling EL expressions (`#{varName}`).

| Category | Scala (`RedisClientPoolOps`) | Java / Kotlin (`RedisClientPoolJava`) | Notes |
|---|---|---|---|
| Strings | `GET(key)`, `SET(key, value)`, `GETSET(key, value)`, `SETNX(key, value)`, `SETEX(key, expiry, value)`, `setExL(key, expiryL, value)`, `MGET(key, keys*)`, `MSET(kvs*)` | `GET`, `SET`, `GETSET`, `SETNX`, `SETEX(key, longExpiry, value)`, `MGET(key, keys...)` | `MSET` and `setExL` are Scala-only |
| Counters | `INCR(key)`, `INCRBY(key, inc)`, `incrByL(key, incL)`, `DECR(key)`, `DECRBY(key, dec)`, `decrByL(key, decL)` | `INCR`, `INCRBY(key, longInc)`, `DECR`, `DECRBY(key, longDec)` | `incrByL` and `decrByL` are Scala-only |
| Hashes | `HGET(key, field)`, `HSET(key, field, value)`, `HDEL(key, field, fields*)`, `HGETALL(key)`, `HMSET(key, kvs*)`, `HMGET(key, fields*)` | `HGET`, `HSET`, `HDEL`, `HGETALL`, `HMGET` | `HMSET` is Scala-only |
| Lists | `LPUSH(key, val, vals*)`, `RPUSH(key, val, vals*)`, `LPOP(key)`, `RPOP(key)`, `LRANGE(key, start, end)`, `lRangeI(key, startI, endI)`, `LLEN(key)` | `LPUSH`, `RPUSH`, `LPOP`, `RPOP`, `LRANGE(key, intStart, intEnd)`, `LLEN` | `lRangeI` is Scala-only |
| Sets | `SMEMBERS(key)`, `SISMEMBER(key, value)`, `SCARD(key)`, `SADD(key, val, vals*)` (legacy), `SREM(key, val, vals*)` (legacy) | `SMEMBERS`, `SISMEMBER`, `SCARD`, `SADD` (legacy), `SREM` (legacy) | Legacy `SADD` and `SREM` lack `saveAs` and `requestName` |
| Keys | `EXISTS(key)`, `EXPIRE(key, ttl)`, `expireI(key, ttlI)`, `TTL(key)`, `KEYS(pattern)`, `DEL(key, keys*)` (legacy) | `EXISTS`, `EXPIRE(key, intTtl)`, `TTL`, `KEYS`, `DEL` (legacy) | Legacy `DEL` lacks `saveAs` and `requestName` |

### Generic `RedisCommand` Path (Scala)

`GenericRedisActionBuilder(clientPool, session => Validation[RedisCommand])` also accepts `RedisCommand.Sets.SAdd`, `RedisCommand.Sets.SRem`, and `RedisCommand.Keys.Del`, which support `.saveAs(...)` and `.requestName(...)` and supersede the deprecated `RedisSaddAction`, `RedisSremAction`, and `RedisDelAction` classes.

## `SessionStorage` (Scala-only)

Package: `org.galaxio.gatling.storage._`. There is no Java or Kotlin facade for `SessionStorage`.

### Construction and Configuration

| Constructor / Member | Signature | Behavior |
|---|---|---|
| `SessionStorage()` | `SessionStorage.apply()` | In-memory `ConcurrentLinkedQueue[Record[Any]]` with `backend = None` |
| `SessionStorage(backend)` | `SessionStorage.apply(backend: StorageBackend)` | In-memory queue paired with `Some(backend)` |
| `withBackend` | `def withBackend(b: StorageBackend): SessionStorage` | Returns a new instance copying existing records and attaching `b`; subsequent mutations do not cross instances |
| `backend` | `val backend: Option[StorageBackend]` | Current backend |

### Session Operations

| Method | Signature | Behavior |
|---|---|---|
| `save` | `def save(keys: String*): ChainBuilder` | Appends a record of present session attributes for `keys`; skips absent keys; skips if none exist |
| `saveAll` | `def saveAll: ChainBuilder` | Appends a record containing all session attributes if non-empty |
| `toFeeder` | `def toFeeder: IndexedSeq[Record[Any]]` | Snapshot of current records (Gatling rejects empty feeders at startup) |
| `size` | `def size: Int` | Number of stored records |
| `clear()` | `def clear(): Unit` | Empties in-memory records (does not call `backend.clear()`) |
| `persist()` | `def persist(): ChainBuilder` | Calls `backend.foreach(_.save(...))` on every virtual user execution |
| `load()` | `def load(): SessionStorage` | Appends `backend.load()` records into this storage and returns `this` |
| `restoreCookies` | `def restoreCookies(setCookieField: String, domain: String): ChainBuilder` | Parses `Set-Cookie` string(s) (newline-separated) from `setCookieField` via `CookieParser.parse`, registers each cookie in Gatling's cookie jar for `domain` with path `/`, and sets each cookie `name -> value` as a session attribute |

### `restoreCookies` Details

- Per-cookie `Path`, `Max-Age`, `Secure`, and `HttpOnly` attributes parsed by `CookieParser` are not forwarded to Gatling's `addCookie` call (cookies are always added with `.withDomain(domain)` and default path `/`).
- If `setCookieField` is absent or not a `String`, `restoreCookies` is a no-op.
- Internally, `restoreCookies` loops via `.foreach(..., "cookie")` and removes its internal temporary session attribute; when at least one cookie is restored, the session retains the `"cookie"` map attribute holding the last restored cookie's `name` and `value`.

## `StorageBackend` Implementations

All backends implement `org.galaxio.gatling.storage.StorageBackend` (`save(records: Seq[Record[Any]])`, `load(): Seq[Record[Any]]`, `clear(): Unit`). Records are serialized through `json4s` (`DefaultFormats`).

| Backend | Constructor defaults | `save` behavior | `load` behavior | `clear` behavior | Error behavior |
|---|---|---|---|---|---|
| `JsonFileBackend` | `(filePath: String)` | Overwrites file with pretty JSON | Returns `Seq.empty` if file is missing | Deletes file if it exists | `IOException` on write failure; json4s `ParseException` / `MappingException` on invalid JSON |
| `RedisBackend` | `(host: String, port: Int = 6379, storageKey: String = "gatling:auth:storage")` | Overwrites `storageKey` via `SET` | Returns `Seq.empty` if key is missing | Deletes `storageKey` via `DEL` | Throws `StorageWriteException` if `SET` returns false or `DEL` returns `None`; underlying Redis client exceptions propagate directly |
| `JdbcStorageBackend` | `(jdbcUrl: String, tableName: String = "gatling_session_storage", username: String = "", password: String = "")` | Auto-creates table if needed and batch-inserts rows | Auto-creates table if needed and reads `ORDER BY id` | Auto-creates table if needed and executes `DELETE FROM <tableName>` | Throws `IllegalArgumentException` at construction if `tableName` does not match `[A-Za-z_][A-Za-z0-9_]*` |

### `JdbcStorageBackend` Table Schema

Created once per instance on first access:

```sql
CREATE TABLE IF NOT EXISTS <tableName> (
  id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  record_data TEXT NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
)
```

PostgreSQL is the only supported database. No JDBC driver is bundled by `gatling-picatinny`; add the PostgreSQL driver to your project's dependencies.
