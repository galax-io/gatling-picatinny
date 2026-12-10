# Templates

Gatling Picatinny includes a type-safe DSL for assembling JSON and XML request
bodies with Gatling EL interpolation (`Syntax` and `HttpBodyExt` in Scala;
`TemplateSyntax` in Java and Kotlin) plus a `Templates` trait for loading
classpath template files.

## DSL operators and escaping

In Scala, import `Syntax._` and `HttpBodyExt._` to construct JSON and XML
bodies inline on `HttpRequestBuilder`. In Java and Kotlin, import static methods
from `TemplateSyntax`.

| Scala operator | Java and Kotlin method | Meaning | JSON output |
|---|---|---|---|
| `"field" - "value"` | `field("field", "value")` | Literal string | `"field": "value"` |
| `"field" - 42` | `field("field", 42)` | Literal number or boolean | `"field": 42` |
| `"field" ~ "var"` | `sessionVar("field", "var")` | String EL reference | `"field": "#{var}"` |
| `"field" ~ 1` | — | Unquoted EL reference | `"field": #{1}` |
| `"field"` (implicit) | `sessionVar("field", "field")` | Same-name EL reference | `"field": "#{field}"` |
| `"field" > (1, 2, 3)` | `fieldArr("field", 1, 2, 3)` | Array | `"field": [1,2,3]` |
| `"field" - ("a" - 1)` | `fieldObj("field", field("a", 1))` | Nested object | `"field": {"a": 1}` |
| `"field" - nullVal` | `fieldNull("field")` | Null value | `"field": null` |

Key serialization and escaping behaviors:

- **JSON escaping:** Escapes `"`, `\`, `\n`, `\r`, `\t`, `\b`, `\f`, and other
  C0 control characters (`\u00XX`). Non-finite `Double`/`Float` values (`NaN`,
  `Infinity`) emit `null`.
- **XML escaping:** Escapes `&`, `<`, `>`, `"`, and `'`. `nullVal` renders as
  a self-closing tag (`<field/>`), and non-finite floating-point values emit an
  empty element body.
- **Content-Type headers:** `jsonBody` calls Gatling's `.asJson`, and `xmlBody`
  calls `.asXml`.
- **Additional helpers:** `Syntax` and `TemplateSyntax` also provide
  `emptyJson` (`"{}"`) and `emptyArr` (`"[]"`). Scala `Syntax` adds `obj(...)`,
  `arr(...)`, `makeArrJson(...)`, and `makeXmlArray(...)`, while `HttpBodyExt`
  adds `.body(rawString)` with Gatling EL compilation.

## Build JSON request bodies

Use `jsonBody` directly on HTTP requests in Scala, or `makeJson` with Gatling's
`.body(StringBody(json)).asJson` in Java and Kotlin.

Scala:

```scala
import org.galaxio.gatling.templates.HttpBodyExt._
import org.galaxio.gatling.templates.Syntax._

val sendJson = scenario("Post JSON")
  .exec(
    http("PostData")
      .post("/orders")
      .jsonBody(
        "id" - 23,
        "name",
        "project" - (
          "id" ~ "projectId",
          "name" - "Billing Service",
          "sub" > (1, 2, 3, 4, 5, 6),
        ),
        "deleted" - nullVal,
      ),
  )
```

Java:

```java
import static org.galaxio.gatling.javaapi.TemplateSyntax.*;

String json = makeJson(
    field("id", 23),
    sessionVar("name", "name"),
    fieldObj("project",
        sessionVar("id", "projectId"),
        field("name", "Billing Service"),
        fieldArr("sub", 1, 2, 3, 4, 5, 6)
    ),
    fieldNull("deleted")
);

// Attach with Gatling: .body(StringBody(json)).asJson()
```

Kotlin:

```kotlin
import org.galaxio.gatling.javaapi.TemplateSyntax.*

val json = makeJson(
    field("id", 23),
    sessionVar("name", "name"),
    fieldObj("project",
        sessionVar("id", "projectId"),
        field("name", "Billing Service"),
        fieldArr("sub", 1, 2, 3, 4, 5, 6),
    ),
    fieldNull("deleted"),
)
```

`makeJson` produces compact output with no whitespace after commas:

```json
{"id": 23,"name": "#{name}","project": {"id": "#{projectId}","name": "Billing Service","sub": [1,2,3,4,5,6]},"deleted": null}
```

## Build XML request bodies

Use `xmlBody` in Scala or `makeXml` in Java and Kotlin to emit XML elements.

Scala:

```scala
import org.galaxio.gatling.templates.HttpBodyExt._
import org.galaxio.gatling.templates.Syntax._

http("PostXml")
  .post("/orders")
  .xmlBody(
    "id" - 23,
    "name" ~ "userName",
    "tags" > ("alpha", "beta"),
  )
```

Java:

```java
import static org.galaxio.gatling.javaapi.TemplateSyntax.*;

String xml = makeXml(
    field("id", 23),
    sessionVar("name", "userName"),
    fieldArr("tags", "alpha", "beta")
);
```

Kotlin:

```kotlin
import org.galaxio.gatling.javaapi.TemplateSyntax.*

val xml = makeXml(
    field("id", 23),
    sessionVar("name", "userName"),
    fieldArr("tags", "alpha", "beta"),
)
```

The XML example produces:

```xml
<id>23</id><name>#{userName}</name><tags><item>alpha</item><item>beta</item></tags>
```

## Load file templates with `Templates` and `postTemplate`

In Scala, mix in the `org.galaxio.gatling.templates.Templates` trait to load
files from the classpath `templates/` directory (for example,
`src/test/resources/templates/`) and send them as `POST` requests with
`ElFileBody`.

Place your template files under `src/test/resources/templates/`:

```text
src/test/resources/
├── gatling.conf
├── logback.xml
├── simulation.conf
└── templates/
    ├── create_order.json
    └── update_order.json
```

Reference templates by filename without extension:

```scala
import io.gatling.core.Predef._
import io.gatling.core.structure.ScenarioBuilder
import org.galaxio.gatling.templates.Templates

class OrderScenario extends Templates {
  val sendTemplates: ScenarioBuilder =
    scenario("Templates scenario")
      .exec(postTemplate("create_order", "/orders"))
      .exec(postTemplate("update_order", "/orders/update"))
}
```

`Templates` initializes `templates` lazily on first access and works whether
resources live on the filesystem or inside a packaged JAR:

- If no `templates` directory exists on the classpath, first access fails fast
  with an `IllegalStateException`.
- If a requested template name isn't found, `postTemplate` throws a
  `NoSuchElementException` listing all discovered template keys.
- `Templates` and `postTemplate` are Scala-only; Java and Kotlin simulations
  use `ElFileBody` from Gatling directly or `TemplateSyntax` for inline bodies.

## Next steps

Pair dynamic request bodies with data generators and transaction tracking:

- Learn how to combine request bodies with generated feeder attributes in
  [Picatinny Faker API](faker-api.md).
- Wrap template requests inside timed transactions in
  [Transactions](transactions.md).
