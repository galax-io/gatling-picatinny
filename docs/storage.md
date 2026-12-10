# Storage

`SessionStorage` collects Gatling session attributes in memory, exports them as
feeders, persists them across simulation runs through pluggable backends, and
restores `Set-Cookie` headers into Gatling's cookie jar.

<!-- prettier-ignore -->
> [!NOTE]
> `SessionStorage` and `StorageBackend` are available only in the Scala API
> (`org.galaxio.gatling.storage`). There is no Java or Kotlin facade.

## Create a `SessionStorage`

Import `org.galaxio.gatling.storage._` and instantiate an in-memory or
backend-backed storage instance.

```scala
import org.galaxio.gatling.storage._

val inMemory  = SessionStorage()
val persisted = SessionStorage(JsonFileBackend("users.json"))
val moved     = inMemory.withBackend(RedisBackend("localhost"))
val current   = moved.backend // Some(RedisBackend(...)); None for SessionStorage()
```

`SessionStorage()` stores records in a thread-safe `ConcurrentLinkedQueue`
inside one JVM so multiple virtual users can write concurrently.
`withBackend(b)` returns a new `SessionStorage` with a snapshot copy of the
current records and backend `b`; later writes to one copy don't affect the
other.

## Save session data

Use `save(keys*)` to capture selected session attributes or `saveAll` to
capture every attribute in the session.

```scala
val login = scenario("login")
  .exec(http("login").post("/login").check(jsonPath("$.token").saveAs("token")))
  .exec(inMemory.save("userId", "token"))

val audit = scenario("audit")
  .exec(inMemory.saveAll)

val savedCount: Int = inMemory.size
inMemory.clear()
```

`save(keys*)` skips keys absent from the session and adds no record if none of
the listed keys exist. `clear()` removes all in-memory records without touching
a backend.

## Feed scenarios from saved records

Call `toFeeder` to obtain an `IndexedSeq[Record[Any]]` snapshot compatible with
Gatling's `.queue`, `.circular`, `.random`, and `.shuffle` strategies.

```scala
val previous = SessionStorage(JsonFileBackend("users.json")).load()

val api = scenario("api")
  .feed(previous.toFeeder.circular)
  .exec(http("data").get("/data").header("Authorization", "Bearer #{token}"))
```

Because `toFeeder` snapshots the storage at the moment it's called, a feeder
built during simulation assembly contains only records already present (for
example, loaded via `load()`), not records saved later during the same run.
Gatling rejects empty feeders (`requirement failed: Feeder must not be empty`),
so verify `storage.size > 0` before feeding a scenario.

## Persist records between runs

Save collected records once at the end of run 1 using an `after` hook or a
single-user trailing scenario with `persist()`.

```scala
val storage = SessionStorage(JsonFileBackend("users.json"))

after {
  storage.backend.foreach(_.save(storage.toFeeder))
}
```

If you use `storage.persist()` inside a scenario, run it with a single virtual
user in `.andThen(...)` because every virtual user reaching `persist()` invokes
`backend.save(...)` again:

```scala
val persistOnce = scenario("persist").exec(storage.persist())

setUp(
  login.inject(atOnceUsers(100)).andThen(persistOnce.inject(atOnceUsers(1))),
)
```

In run 2, call `.load()` before building the feeder. `load()` appends the
backend's records to the storage and returns the same `SessionStorage`
instance. Records serialize through JSON, so strings preserve their type while
other types aren't guaranteed to round-trip with the exact original Scala type.

## Built-in storage backends

Three built-in `StorageBackend` implementations cover JSON files, Redis, and
JDBC databases. You can also implement the `StorageBackend` trait (`save`,
`load`, `clear`) for custom stores.

| Backend | Parameters and defaults | `save` behavior | Failure behavior |
|---|---|---|---|
| `JsonFileBackend` | `filePath` | Overwrites JSON file (`load()` returns empty if file is absent; `clear()` deletes file) | Throws `IOException` on write error; `ParseException` or `MappingException` on invalid JSON |
| `RedisBackend` | `host`, `port = 6379`, `storageKey = "gatling:auth:storage"` | Overwrites the Redis key (`clear()` deletes key) | Throws `StorageWriteException` if Redis `SET` returns false or `DEL` returns empty; passes through Redis client errors |
| `JdbcStorageBackend` | `jdbcUrl`, `tableName = "gatling_session_storage"`, `username = ""`, `password = ""` | Appends rows in batches (`clear()` runs `DELETE FROM`) | Throws `IllegalArgumentException` at construction if `tableName` isn't a valid `[A-Za-z_][A-Za-z0-9_]*` SQL identifier |

### Configure `JdbcStorageBackend`

Add your database JDBC driver to your test dependencies (Gatling Picatinny
doesn't bundle a driver; integration tests run against PostgreSQL).

```scala
val backend = JdbcStorageBackend(
  jdbcUrl = "jdbc:postgresql://localhost:5432/perf",
  username = "perf",
  password = sys.env("PERF_DB_PASSWORD"),
)
val storage = SessionStorage(backend)

backend.clear()
```

On first access, `JdbcStorageBackend` creates the table with `id` (primary key
identity column), `record_data` (`TEXT NOT NULL`), and `created_at`
(`TIMESTAMP DEFAULT CURRENT_TIMESTAMP`). `load()` returns rows ordered by `id`.

## Restore cookies into Gatling's cookie jar

Use `restoreCookies(setCookieField, domain)` to parse raw `Set-Cookie` strings
stored in a session attribute, register each cookie in Gatling's cookie jar for
`domain` with path `/`, and also save each cookie's `name -> value` as a
session attribute.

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

Keep these behaviors in mind when calling `restoreCookies`:

- Calling `restoreCookies` again with the same cookie name and `domain`
  overwrites the cookie in the jar, which enables role switching within one
  scenario.
- If `setCookieField` is missing or not a `String`, `restoreCookies` performs no
  cookie updates.
- Cookie `path`, `max-age`, `secure`, and `httpOnly` attributes aren't
  forwarded into Gatling's `addCookie` call (all restored cookies use path `/`).
- Gatling's internal `foreach` loop stores the last restored cookie map under
  the session attribute `cookie`, which overwrites any existing `cookie`
  attribute you set and is included if you call `saveAll`.

## Next steps

Review runnable cookie-restoration examples and upgrade notes:

- Inspect the working `restoreCookies` role-switch scenario in
  [`Debug.scala`](../examples/scala-sbt-example/src/test/scala/org/galaxio/performance/picatinny/Debug.scala).
- Review the `v1.22.0` cookie-jar change in [Migration guide](migration.md).
