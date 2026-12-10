# Feeders, Session Storage & Redis Reference

Complete reference for non-Faker feeders (`org.galaxio.gatling.feeders` and `org.galaxio.gatling.javaapi.Feeders`), `SessionStorage` (`org.galaxio.gatling.storage`), and Redis scenario actions (`org.galaxio.gatling.redis` and `org.galaxio.gatling.javaapi.redis`).

---

## Non-Faker Feeders

### `VaultFeeder`

- **Scala:** `org.galaxio.gatling.feeders.VaultFeeder` + `DuplicateKeyStrategy` (`FailOnDuplicate`, `LastWins`, `FirstWins`)
- **Java/Kotlin:** `org.galaxio.gatling.javaapi.Feeders` (`VaultFeeder`, `VaultFeederWithToken`, `VaultFeederFromPaths`, plus constants `FAIL_ON_DUPLICATE`, `LAST_WINS`, `FIRST_WINS`)
- **Protocol:** HashiCorp Vault HTTP v1 (`kv` Secret Engine), AppRole (`/v1/auth/approle/login`) or `X-Vault-Token` header. Logs a warning if `vaultUrl` uses plaintext `http://` on a non-loopback host. Default timeout: `5` seconds.

| Method | Parameters | Behavior |
|---|---|---|
| `VaultFeeder(...)` | `vaultUrl, secretPath, roleId, secretId, keys, timeoutInSeconds = 5` | Authenticates via AppRole, fetches one path, filters to `keys`, returns 1-record feeder |
| `VaultFeeder.withToken(...)` / `VaultFeederWithToken(...)` | `vaultUrl, secretPath, vaultToken, keys, timeoutInSeconds = 5` | Reads one path with an existing Vault token |
| `VaultFeeder.fromPaths(...)` / `VaultFeederFromPaths(...)` | `vaultUrl, roleId, secretId, paths, onDuplicate = FailOnDuplicate, timeoutInSeconds = 5` | Logs in once, merges selected keys from multiple `(secretPath, keys)` pairs using `FailOnDuplicate`, `LastWins`, or `FirstWins` |

### `EnvFeeder` *(Scala-only)*

Package: `org.galaxio.gatling.feeders.EnvFeeder`

- `EnvFeeder(keys: List[String], prefix: String = "")`: reads `keys` from `sys.env` into a 1-record feeder (strips `prefix` when present; returns `IndexedSeq.empty` if none are set).
- `EnvFeeder.withPrefix(prefix: String)`: reads all `sys.env` entries starting with `prefix` (must be non-empty) and strips `prefix` from the feeder keys.

### `HttpJsonFeeder` *(Scala-only)*

Package: `org.galaxio.gatling.feeders.HttpJsonFeeder`

- `HttpJsonFeeder(url: String, keys: List[String], headers: Seq[String] = Seq.empty)`: performs an HTTP GET, parses top-level JSON fields, converts non-string values to strings (`null` → `"null"`), and returns a 1-record feeder filtered to `keys`.

### `SeparatedValuesFeeder`

- **Scala:** `org.galaxio.gatling.feeders.SeparatedValuesFeeder`
- **Java/Kotlin:** `org.galaxio.gatling.javaapi.Feeders.SeparatedValuesFeeder`

Splits delimited values (trimming whitespace) into `IndexedSeq[Record[String]]` (`FeederBuilderBase[String]`):

- `apply(paramName, source: String, separator: Char)` / `.csv(...)` / `.ssv(...)` / `.tsv(...)`
- `apply(paramName, source: Seq[String], separator: Char)` *(Java: `List<String>`)* / `.csv` / `.ssv` / `.tsv`
- `apply(paramPrefix: Option[String], source: Seq[Map[String, Any]], separator: Char)` *(Java: `Optional<String>, List<Map<String, Object>>`)* / `.csv` / `.ssv` / `.tsv` (prefixes keys with `${pfx}_` when present)

### `SequentialFeeder`, `CurrentDateFeeder`, `CustomFeeder`, and package helpers

| API | Scala (`org.galaxio.gatling.feeders`) | Java/Kotlin (`org.galaxio.gatling.javaapi.Feeders`) | Notes |
|---|---|---|---|
| `SequentialFeeder` | `(paramName, start = 0, step = 1): Feeder[Long]` | `(paramName)` / `(paramName, start, step)` | Thread-safe `AtomicLong` counter |
| `CurrentDateFeeder` | `(paramName, datePattern, timezone = ZoneId.systemDefault()): Feeder[String]` | `(paramName, datePattern)` / `(paramName, datePattern, timezone)` | Evaluates current timestamp on each pull |
| `CustomFeeder` | `(paramName, f: => T): Feeder[T]` | `(paramName, scala.Function0<T> f)` | Wraps a by-name generator function |
| `feeder` / `feederT` / `**` / `toFiniteLength` | `org.galaxio.gatling.feeders.*` | — | Scala package-object helpers (`**` zips two feeders; `toFiniteLength(n)` takes `n` records) |

### Deprecated feeders & generators

All `Random*Feeder` classes (`RandomDateFeeder`, `RandomDateRangeFeeder`, `RandomDigitFeeder`, `RandomJurITNFeeder`, `RandomKPPFeeder`, `RandomNatITNFeeder`, `RandomOGRNFeeder`, `RandomPANFeeder`, `RandomPSRNSPFeeder`, `RandomPhoneFeeder`, `RandomRangeStringFeeder`, `RandomRusPassportFeeder`, `RandomSNILSFeeder`, `RandomStringFeeder`, `RandomUUIDFeeder`) and `RegexFeeder` are `@deprecated` in favor of `Faker.*` + `GeneratedFeeder`. See [Migration Guide](../how-to/migration.md#deprecations-and-replacements).

---

## `SessionStorage` *(Scala-only)*

Package: `org.galaxio.gatling.storage`

### `SessionStorage` methods

| Member | Signature / behavior |
|---|---|
| `SessionStorage()` / `SessionStorage(backend)` | Thread-safe `ConcurrentLinkedQueue[Record[Any]]` in-memory store with optional `StorageBackend` |
| `backend: Option[StorageBackend]` | Current backend |
| `withBackend(b: StorageBackend): SessionStorage` | Returns a new `SessionStorage` with a snapshot copy of current records and backend `b` |
| `save(keys: String*): ChainBuilder` | Saves a record containing whichever of `keys` exist in the session (no-op if none exist) |
| `saveAll: ChainBuilder` | Saves the entire `session.attributes` map when non-empty |
| `toFeeder: IndexedSeq[Record[Any]]` | Snapshot of current records (Gatling rejects feeding an empty `IndexedSeq`) |
| `size: Int` / `clear(): Unit` | Current record count / clears in-memory records |
| `persist(): ChainBuilder` | Writes all current in-memory records to `backend` for each VU executing the step |
| `load(): SessionStorage` | Appends records loaded from `backend` into memory and returns `this` |
| `restoreCookies(setCookieField, domain): ChainBuilder` | Parses `Set-Cookie` string from `setCookieField`, sets each `name -> value` session attribute, and adds each cookie to Gatling's cookie jar for `domain` with path `/`. Also leaves `cookie` map attribute for the last restored cookie |

### `StorageBackend` implementations

| Backend | Constructor & defaults | Persistence semantics & error contracts |
|---|---|---|
| `JsonFileBackend` | `(filePath: String)` | `save` overwrites JSON file; `load` returns `Seq.empty` if absent; `clear` deletes file if present. Throws `IOException` on write failure, json4s `ParseException`/`MappingException` on invalid JSON |
| `RedisBackend` | `(host: String, port: Int = 6379, storageKey: String = "gatling:auth:storage")` | `save` overwrites one Redis key; `load` returns `Seq.empty` when missing; `clear` deletes key. Throws `StorageWriteException` if Redis rejects `SET` or `DEL` returns `None`; client errors (e.g. `NOAUTH`, `READONLY`) propagate directly |
| `JdbcStorageBackend` | `(jdbcUrl: String, tableName: String = "gatling_session_storage", username: String = "", password: String = "")` | Auto-creates `(id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY, record_data TEXT NOT NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)` once per instance; `save` **appends** rows; `load` reads ordered by `id`; `clear` executes `DELETE FROM $tableName`. Throws `IllegalArgumentException` if `tableName` does not match `[A-Za-z_][A-Za-z0-9_]*`. Bring your own JDBC driver (tested with PostgreSQL) |

---

## Redis Scenario Actions

- **Scala:** `import com.redis.RedisClientPool` and `import org.galaxio.gatling.redis.RedisActionBuilder._`
- **Java/Kotlin:** `org.galaxio.gatling.javaapi.redis.RedisClientPoolJava` (constructors: `(host, port)`, `(io.gatling.javaapi.redis.RedisClientPool)`, `(com.redis.RedisClientPool)`)

### Builder modifiers

On `GenericRedisActionBuilder` (Scala) and `RedisGenericActionBuilder` (Java/Kotlin):
- `.saveAs(variable: String)` — saves `Option[Any]` result into the session when `Some(value)`
- `.requestName(name: String)` — reports `OK`/`KO` timing to Gatling `StatsEngine` under `name` (without `.requestName`, Redis steps are excluded from Gatling statistics)

### All 33 Redis commands

| Category | Command | Scala (`RedisClientPoolOps`) | Java/Kotlin (`RedisClientPoolJava`) | Notes |
|---|---|---|---|---|
| **Strings** | `GET` | `GET(key)` | `GET(key)` | Generic |
| | `SET` | `SET(key, value)` | `SET(key, value)` | Generic |
| | `GETSET` | `GETSET(key, value)` | `GETSET(key, value)` | Generic |
| | `SETNX` | `SETNX(key, value)` | `SETNX(key, value)` | Generic |
| | `SETEX` | `SETEX(key, expiry, value)` / `setExL(key, expiry: Expression[Long], value)` | `SETEX(key, long expiry, value)` | Generic |
| | `MGET` | `MGET(key, keys*)` | `MGET(key, keys...)` | Generic |
| | `MSET` | `MSET(kvs: (Expression[Any], Expression[Any])*)` | — | **Scala-only** |
| **Counters** | `INCR` | `INCR(key)` | `INCR(key)` | Generic |
| | `INCRBY` | `INCRBY(key, increment)` / `incrByL(key, increment: Expression[Long])` | `INCRBY(key, long increment)` | Generic |
| | `DECR` | `DECR(key)` | `DECR(key)` | Generic |
| | `DECRBY` | `DECRBY(key, decrement)` / `decrByL(key, decrement: Expression[Long])` | `DECRBY(key, long decrement)` | Generic |
| **Hashes** | `HGET` | `HGET(key, field)` | `HGET(key, field)` | Generic |
| | `HSET` | `HSET(key, field, value)` | `HSET(key, field, value)` | Generic |
| | `HDEL` | `HDEL(key, field, fields*)` | `HDEL(key, field, fields...)` | Generic |
| | `HGETALL` | `HGETALL(key)` | `HGETALL(key)` | Generic |
| | `HMSET` | `HMSET(key, kvs: (Expression[Any], Expression[Any])*)` | — | **Scala-only** |
| | `HMGET` | `HMGET(key, fields*)` | `HMGET(key, fields...)` | Generic |
| **Lists** | `LPUSH` | `LPUSH(key, value, values*)` | `LPUSH(key, value, values...)` | Generic |
| | `RPUSH` | `RPUSH(key, value, values*)` | `RPUSH(key, value, values...)` | Generic |
| | `LPOP` | `LPOP(key)` | `LPOP(key)` | Generic |
| | `RPOP` | `RPOP(key)` | `RPOP(key)` | Generic |
| | `LRANGE` | `LRANGE(key, start, end)` / `lRangeI(key, start: Expression[Int], end: Expression[Int])` | `LRANGE(key, int start, int end)` | Generic |
| | `LLEN` | `LLEN(key)` | `LLEN(key)` | Generic |
| **Keys** | `DEL` | `DEL(key, keys*)` (`RedisDelActionBuilder`) | `DEL(key)` / `DEL(key, keys...)` / `DEL(key, List)` | Legacy builder (no `.saveAs`/`.requestName`); use `GenericRedisActionBuilder` + `RedisCommand.Keys.Del` in Scala |
| | `EXISTS` | `EXISTS(key)` | `EXISTS(key)` | Generic |
| | `EXPIRE` | `EXPIRE(key, ttl)` / `expireI(key, ttl: Expression[Int])` | `EXPIRE(key, int ttl)` | Generic |
| | `TTL` | `TTL(key)` | `TTL(key)` | Generic |
| | `KEYS` | `KEYS(pattern)` | `KEYS(pattern)` | Generic |
| **Sets** | `SADD` | `SADD(key, value, values*)` (`RedisSaddActionBuilder`) | `SADD(key, value)` / `SADD(key, value, values...)` / `SADD(key, value, List)` | Legacy builder (no `.saveAs`/`.requestName`); use `GenericRedisActionBuilder` + `RedisCommand.Sets.SAdd` in Scala |
| | `SREM` | `SREM(key, value, values*)` (`RedisSremActionBuilder`) | `SREM(key, value)` / `SREM(key, value, values...)` / `SREM(key, value, List)` | Legacy builder (no `.saveAs`/`.requestName`); use `GenericRedisActionBuilder` + `RedisCommand.Sets.SRem` in Scala |
| | `SMEMBERS` | `SMEMBERS(key)` | `SMEMBERS(key)` | Generic |
| | `SISMEMBER` | `SISMEMBER(key, value)` | `SISMEMBER(key, value)` | Generic |
| | `SCARD` | `SCARD(key)` | `SCARD(key)` | Generic |
