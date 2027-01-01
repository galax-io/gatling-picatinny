# Feeders Reference

This reference covers Picatinny's feeder builders, feeder combinators, external-source feeders, and Java/Kotlin parity. For generator methods under `Faker.*` and `FakerApi`, see the [Faker API Reference](faker-api.md).

## Packages

| Language | Primary imports |
|---|---|
| Scala (Faker feeders & combinators) | `org.galaxio.gatling.feeders.faker._`, `org.galaxio.gatling.feeders.faker.Predef._` |
| Scala (Standard & external feeders) | `org.galaxio.gatling.feeders._` |
| Java / Kotlin | `org.galaxio.gatling.javaapi.Feeders`, `org.galaxio.gatling.javaapi.FakerApi` |

## `GeneratedFeeder`

Bridges lazy `Generator[A]` values to Gatling feeders (`Iterator[Map[String, Any]]` in Scala, `Iterator<Map<String, Object>>` in Java/Kotlin).

### Scala (`org.galaxio.gatling.feeders.faker.GeneratedFeeder`)

| Method | Signature | Return type | Notes |
|---|---|---|---|
| `apply` | `GeneratedFeeder(fields: Field[_]*)` | `Feeder[Any]` | Infinite feeder; requires at least one field. Tuple `(name, gen)` converts implicitly to `Field[A]` via `Predef._` |
| `generated` | `GeneratedFeeder.generated(fields: Field[_]*)` | `Feeder[Any]` | Named alias for `apply` |
| `single` | `GeneratedFeeder.single[A](name: String, generator: Generator[A])` | `Feeder[A]` | Typed single-field infinite feeder; `name` must be non-empty |
| `records` | `GeneratedFeeder.records(generator: Generator[Map[String, Any]])` | `Feeder[Any]` | Infinite feeder from a composed whole-record generator |
| `withGenerated` | `GeneratedFeeder.withGenerated[A, B](feeder: Feeder[A], name: String, generator: Generator[B])` | `Feeder[Any]` | Adds one generated field to each record of `feeder` |
| `withGenerated` | `GeneratedFeeder.withGenerated[A](feeder: Feeder[A], fields: Field[_]*)` | `Feeder[Any]` | Adds multiple generated fields to each record of `feeder` |
| `recordsFrom` | `GeneratedFeeder.recordsFrom(records: Iterable[Map[String, Any]])` | `IndexedSeq[Record[Any]]` | Materializes a non-empty finite collection for Gatling strategies (`.circular`, `.queue`, `.random`, `.shuffle`) |

### Java and Kotlin (`org.galaxio.gatling.javaapi.Feeders`)

| Method | Return type | Notes |
|---|---|---|
| `GeneratedFeeder(Field<?>... fields)` | `Iterator<Map<String, Object>>` | Build fields via `FakerApi.field(name, generator)` |
| `GeneratedFeeder(String name, Generator<A> generator)` | `Iterator<Map<String, Object>>` | Single-field infinite feeder |

## Scala Feeder and Collection Syntax (`faker.Predef._`)

Imported via `import org.galaxio.gatling.feeders.faker.Predef._`:

### `GeneratorOps` and Formatting Extensions

| Receiver | Method | Return type | Description |
|---|---|---|---|
| `Generator[A]` | `.toFeeder(name)` | `Feeder[A]` | Equivalent to `GeneratedFeeder.single(name, gen)` |
| `Generator[LocalDate]` | `.format(pattern)` | `Generator[String]` | Formats with `DateTimeFormatter.ofPattern(pattern)` |
| `Generator[LocalDateTime]` | `.format(pattern)` | `Generator[String]` | Formats with `DateTimeFormatter.ofPattern(pattern)` |

### `FeederOps` (`Feeder[A]`)

| Method | Return type | Behavior |
|---|---|---|
| `.withGenerated(name, gen)` | `Feeder[Any]` | Appends one generated field per record |
| `.withGenerated(fields*)` | `Feeder[Any]` | Appends multiple generated fields per record |
| `.rename(from, to)` | `Feeder[Any]` | Renames key `from` to `to` if present |
| `.renameKeys(mapping: Map[String, String])` | `Feeder[Any]` | Applies key renames in `mapping` |
| `.prefixKeys(prefix: String)` | `Feeder[Any]` | Prepends `prefix` to all keys |
| `.suffixKeys(suffix: String)` | `Feeder[Any]` | Appends `suffix` to all keys |
| `.dropKeys(keys: String*)` | `Feeder[Any]` | Removes specified keys |
| `.selectKeys(keys: String*)` | `Feeder[Any]` | Retains only specified keys |
| `.withDefaults(defaults: (String, Any)*)` | `Feeder[Any]` | Inserts default key-value pairs only for keys absent from the record |
| `.requireKeys(keys: String*)` | `Feeder[A]` | Throws `IllegalArgumentException` if any required key is missing |
| `.mapRecord(f: Map[String, Any] => Map[String, Any])` | `Feeder[Any]` | Transforms each record map |
| `.takeRecords(n: Int)` | `Vector[Map[String, Any]]` | Materializes `n` records (`n >= 0`) |

### `IterableOps` and `MapOps`

| Receiver | Method | Return type |
|---|---|---|
| `Iterable[A]` | `.toFeeder(name: String)` | `IndexedSeq[Record[Any]]` |
| `Iterable[A]` | `.toFeeder(mapping: A => Map[String, Any])` | `IndexedSeq[Record[Any]]` |
| `Map[String, Any]` | `.toSingleRecordFeeder` | `IndexedSeq[Record[Any]]` |

### Legacy Package-Object Feeder Extensions (`org.galaxio.gatling.feeders._`)

| Receiver / Function | Signature | Return type |
|---|---|---|
| `feeder` | `feeder[T](name: String)(f: => T)` | `Feeder[T]` |
| `feederT` | `feederT[T: Generator](name: String)` | `Feeder[T]` (uses `org.galaxio.gatling.feeders.generators.Generator[T]`) |
| `Feeder[A] ** Feeder[B]` | `feeder ** other` | `Feeder[Any]` (zips and merges records) |
| `Feeder[A].toFiniteLength(n)` | `feeder.toFiniteLength(n: Int)` | `IndexedSeq[Map[String, A]]` |
| `Seq[A].toFeeder(name)` | `sequence.toFeeder(name: String)` | `IndexedSeq[Map[String, A]]` |

## Non-Deprecated Utility Feeders

### `SequentialFeeder`

Monotonic `AtomicLong` sequence feeder.

| Language | Signature | Return type |
|---|---|---|
| Scala | `SequentialFeeder(paramName: String, start: Int = 0, step: Int = 1)` | `Feeder[Long]` |
| Java / Kotlin | `Feeders.SequentialFeeder(String paramName)` / `Feeders.SequentialFeeder(String paramName, Integer start, Integer step)` | `Iterator<Map<String, Object>>` |

### `CustomFeeder`

Infinite feeder backed by a by-name expression / supplier.

| Language | Signature | Return type |
|---|---|---|
| Scala | `CustomFeeder[T](paramName: String, f: => T)` | `Feeder[T]` |
| Java / Kotlin | `Feeders.CustomFeeder(String paramName, scala.Function0<T> f)` | `Iterator<Map<String, Object>>` |

### `CurrentDateFeeder`

Infinite feeder emitting formatted current date/time strings.

| Language | Signature | Return type |
|---|---|---|
| Scala | `CurrentDateFeeder(paramName: String, datePattern: DateTimeFormatter, timezone: ZoneId = ZoneId.systemDefault())` | `Feeder[String]` |
| Java / Kotlin | `Feeders.CurrentDateFeeder(String paramName, DateTimeFormatter datePattern)` / `(..., ZoneId timezone)` | `Iterator<Map<String, Object>>` |

### `SeparatedValuesFeeder`

Splits delimited strings, string sequences, or map values, trimming each split token. In Scala, `apply(...)` returns `IndexedSeq[Record[String]]`, while `csv` / `ssv` / `tsv` return `FeederBuilderBase[String]`; in Java/Kotlin, all methods return `Iterator<Map<String, Object>>`. Throws `IllegalArgumentException` if no records are produced (note that `"".split(separator)` yields a single empty-string element, while separator-only strings produce no records and throw).

| Source | Scala (`SeparatedValuesFeeder.*`) | Java / Kotlin (`Feeders.SeparatedValuesFeeder.*`) |
|---|---|---|
| `String` | `apply(paramName, source, separator)` / `csv` / `ssv` / `tsv` | `apply(paramName, source, separator)` / `csv` / `ssv` / `tsv` |
| `Seq[String]` / `List<String>` | `apply(paramName, source, separator)` / `csv` / `ssv` / `tsv` | `apply(paramName, source, separator)` / `csv` / `ssv` / `tsv` |
| `Seq[Map[String, Any]]` / `List<Map<String, Object>>` | `apply(paramPrefix: Option[String], source, separator)` / `csv` / `ssv` / `tsv` (`paramPrefix` defaults to `None` on `csv`/`ssv`/`tsv` only) | `apply(Optional<String> paramPrefix, source, separator)` / `csv` / `ssv` / `tsv` |

When `paramPrefix` is `Some(pfx)` (or `Optional.of(pfx)`), emitted keys are `s"${pfx}_$k"`; otherwise original map keys are kept.

## External-Source One-Record Feeders

### `VaultFeeder`

Reads secrets from HashiCorp Vault v1 KV API (`/v1/auth/approle/login` and `/v1/<secretPath>`). Emits a warning if a non-loopback `http://` URL is used.

#### Scala (`org.galaxio.gatling.feeders.VaultFeeder`)

| Method | Parameters | Return type |
|---|---|---|
| `apply` | `(vaultUrl, secretPath, roleId, secretId, keys: List[String], timeoutInSeconds: Long = 5)` | `IndexedSeq[Record[String]]` |
| `withToken` | `(vaultUrl, secretPath, vaultToken, keys: List[String], timeoutInSeconds: Long = 5)` | `IndexedSeq[Record[String]]` |
| `fromPaths` | Overloads: `(vaultUrl, roleId, secretId, paths, timeoutInSeconds = 5)`, `(vaultUrl, roleId, secretId, paths, onDuplicate)`, `(vaultUrl, roleId, secretId, paths, onDuplicate, timeoutInSeconds)` | `IndexedSeq[Record[String]]` |

`DuplicateKeyStrategy` values: `DuplicateKeyStrategy.FailOnDuplicate`, `DuplicateKeyStrategy.LastWins`, `DuplicateKeyStrategy.FirstWins`.

#### Java and Kotlin (`org.galaxio.gatling.javaapi.Feeders`)

| Method | Parameters |
|---|---|
| `VaultFeeder` | `(vaultUrl, secretPath, roleId, secretId, List<String> keys [, long timeoutInSeconds])` |
| `VaultFeederWithToken` | `(vaultUrl, secretPath, vaultToken, List<String> keys [, long timeoutInSeconds])` |
| `VaultFeederFromPaths` | `(vaultUrl, roleId, secretId, List<Map.Entry<String, List<String>>> paths [, DuplicateKeyStrategy onDuplicate [, long timeoutInSeconds]])` |

Strategy constants in `Feeders`: `Feeders.FAIL_ON_DUPLICATE`, `Feeders.LAST_WINS`, `Feeders.FIRST_WINS`.

### `EnvFeeder` (Scala-only)

| Method | Signature | Behavior |
|---|---|---|
| `EnvFeeder(keys, prefix = "")` | `(keys: List[String], prefix: String = ""): IndexedSeq[Record[String]]` | Reads `keys` from `sys.env`; skips missing vars; strips `prefix` if non-empty; returns `IndexedSeq.empty` if none found |
| `EnvFeeder.withPrefix(prefix)` | `(prefix: String): IndexedSeq[Record[String]]` | Reads all `sys.env` entries starting with `prefix` (must be non-empty) and strips `prefix` from feeder keys |

### `HttpJsonFeeder` (Scala-only)

| Method | Signature | Behavior |
|---|---|---|
| `HttpJsonFeeder(url, keys, headers = Seq.empty)` | `(url: String, keys: List[String], headers: Seq[String] = Seq.empty): IndexedSeq[Record[String]]` | Issues HTTP GET to `url`, parses top-level JSON fields matching `keys`, converts non-strings via `.toString` (`null` becomes `"null"`) |

`headers` takes alternating `name, value` strings. A response outside 2xx stops the feeder with `HttpClientException`; its message holds the URL with its credentials, query values and fragment replaced by `******`, and up to 500 characters of the body. A secret in the path stays, so pass secrets in headers, not in the URL. If `keys` is non-empty and none of them is found in the JSON, the record is empty and a warning is logged.

## Deprecated Feeders (`Random*Feeder` and `RegexFeeder`)

All Scala `Random*Feeder` objects and `RegexFeeder` in `org.galaxio.gatling.feeders`, and their corresponding static methods in `org.galaxio.gatling.javaapi.Feeders` (except Java `Feeders.RandomDateRangeFeeder`), are deprecated in favor of `Faker.*` with `GeneratedFeeder`. See the [Deprecations Reference](deprecations.md) for the complete symbol-to-replacement mapping.
