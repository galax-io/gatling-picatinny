# Templates and Profiles Reference

This reference documents Picatinny's JSON/XML template DSL, classpath file template loader, and HOCON/YAML traffic profile builders.

## Template Body DSL

### Packages

| Language | Imports |
|---|---|
| Scala (HTTP request extensions & DSL) | `org.galaxio.gatling.templates.HttpBodyExt._`, `org.galaxio.gatling.templates.Syntax._` |
| Scala (Classpath file templates) | `org.galaxio.gatling.templates.Templates` |
| Java / Kotlin | `org.galaxio.gatling.javaapi.TemplateSyntax` |

### Scala DSL (`org.galaxio.gatling.templates.Syntax`)

| Construct | Meaning | JSON output | XML output |
|---|---|---|---|
| `"k" - "val"` | Literal string | `"k": "val"` | `<k>val</k>` |
| `"k" - 42` / `"k" - true` | Literal primitive (`NaN` / `±Infinity` / `null` render as `null` in JSON, empty in XML) | `"k": 42` | `<k>42</k>` |
| `"k" ~ "var"` or `"k".asSessionVar("var")` | Session string EL | `"k": "#{var}"` | `<k>#{var}</k>` |
| `"k" ~ value` or `"k".asSessionVar(value)` (non-String) | Session unquoted EL | `"k": #{value}` | `<k>#{value}</k>` |
| `"k"` (implicit `strToField`) | Same-name session EL | `"k": "#{k}"` | `<k>#{k}</k>` |
| `"k" > (v1, v2, ...)` or `"k".array(seq)` | Array (`"#{var}"` elements auto-become EL; mixed text stays string) | `"k": [v1,v2]` | `<k><item>v1</item><item>v2</item></k>` |
| `"k" - ("a" - 1)` or `"k" - obj("a" - 1)` | Nested object | `"k": {"a": 1}` | `<k><a>1</a></k>` |
| `"k" - nullVal` | Explicit null | `"k": null` | `<k/>` |

Functions in `Syntax`:

| Function | Return type | Description |
|---|---|---|
| `makeJson(fs: Field*)` / `makeJson(fields: List[Field])` | `String` | Compact JSON object string (no spaces after commas) |
| `makeArrJson(vals: List[FieldVal])` | `String` | Compact JSON array string |
| `makeXml(fs: Field*)` / `makeXml(fields: List[Field])` | `String` | Compact XML elements |
| `makeXmlArray(vs: List[FieldVal])` | `String` | Sequence of `<item>...</item>` elements |
| `obj(fs: Field*)` | `ObjectVal` | Nested object value |
| `arr[T](vs: T*)` | `ArrayVal` | Array value (auto-detects exact `#{var}` strings as EL) |
| `emptyJson` / `emptyArr` | `String` | `"{}"` / `"[]"` |

### Escaping Rules

- **JSON**: Escapes `"`, `\`, `\n`, `\r`, `\t`, `\b`, `\f`, and any control character `< ' '` (`\u00XX`) in both field names and string values.
- **XML**: Escapes `&`, `<`, `>`, `"`, `'` in tag names and text values.

### `HttpBodyExt` (`org.galaxio.gatling.templates.HttpBodyExt.BodyOps`)

| Method | Behavior |
|---|---|
| `.body(string: String)` | Sets `StringBody(string.el[String])` |
| `.jsonBody(fs: Field*)` | Sets `StringBody(makeJson(fs: _*).el[String]).asJson` (`Content-Type: application/json`) |
| `.xmlBody(fs: Field*)` | Sets `StringBody(makeXml(fs: _*).el[String]).asXml` (`Content-Type: application/xml`) |

### Java and Kotlin (`org.galaxio.gatling.javaapi.TemplateSyntax`)

| Method | Return type | Equivalent |
|---|---|---|
| `field(name, value)` (`String`, `int`, `long`, `double`, `boolean`) | `Syntax.Field` | `"name" - value` |
| `sessionVar(name, varName)` | `Syntax.Field` | `"name" ~ "varName"` |
| `fieldObj(name, Syntax.Field... fields)` | `Syntax.Field` | `"name" - (fields...)` |
| `fieldArr(name, Object... values)` | `Syntax.Field` | `"name" > (values...)` |
| `fieldNull(name)` | `Syntax.Field` | `"name" - nullVal` |
| `makeJson(Syntax.Field... fields)` | `String` | `Syntax.makeJson(...)` |
| `makeXml(Syntax.Field... fields)` | `String` | `Syntax.makeXml(...)` |
| `emptyJson()` / `emptyArr()` | `String` | `"{}"` / `"[]"` |

## File Templates (`Templates` Trait, Scala-only)

Mix `org.galaxio.gatling.templates.Templates` into a scenario or simulation class:

- Discovers all files directly under classpath `templates/` (both filesystem directories and packaged JAR entries) lazily on first access.
- Template keys are filenames without extension (for example `templates/order.json` registers key `"order"`).
- Throws `IllegalStateException` if no `templates` directory exists on the classpath.
- `templates`: `protected lazy val templates: Map[String, Body with Expression[String]]`.
- `postTemplate(templateName: String, targetUrl: String): HttpRequestBuilder`: builds `http(templateName).post(targetUrl).body(resolveTemplate(templateName))`, throwing `NoSuchElementException` listing available template keys when `templateName` is unknown.

## Profile Builders

### v2 YAML Profile (`ProfileBuilderNew`)

| Language | Entry point | Types |
|---|---|---|
| Scala | `org.galaxio.gatling.profile.ProfileBuilderNew.buildFromYaml(path)` | Returns `Yaml` with `.selectProfile(name): OneProfile`, where `OneProfile` exposes `.toRandomScenario: ScenarioBuilder` |
| Java / Kotlin | `org.galaxio.gatling.javaapi.profile.ProfileBuilderNew.buildFromYaml(path)` | Returns `YamlBuilder` with `.selectProfile(name): OneProfileBuilder`, where `OneProfileBuilder` exposes `.toRandomScenario(): ScenarioBuilder` |

#### Path and Header Validation

- `path` is resolved relative to `user.dir`. Absolute paths and paths escaping `user.dir` via `..` are rejected with `ProfileBuilderException` wrapping `SecurityException`.
- Missing files or invalid YAML/schema throw `ProfileBuilderException` (extends `Throwable` directly, not `Exception`).
- Each header line in `params.headers` must match `Name: Value`; malformed headers throw `ProfileBuilderException` lazily when building the request or scenario (`toRequest`, `toExec`, `toTuple`, or `toRandomScenario`), not during `buildFromYaml`.

#### v2 Schema (`Yaml`)

| Field | Required | Type | Notes |
|---|---|---|---|
| `apiVersion` | Yes | `String` | Document API version (for example `link.ru/v1alpha1`) |
| `kind` | Yes | `String` | Document kind (for example `PerformanceTestProfiles`) |
| `metadata.name`, `metadata.description` | Yes | `String` | Profile metadata |
| `spec.profiles` | Yes | `List[OneProfile]` | Named profile entries |
| `OneProfile.name`, `period`, `protocol` | Yes | `String` | Profile identifier, period label, protocol |
| `OneProfile.profile` | Yes | `List[Request]` | Weighted request definitions |
| `Request.request` | Yes | `String` | Request name |
| `Request.intensity` | Yes | `String` | Parsed via `IntensityConverter.getIntensityFromString` to compute `randomSwitch` weights |
| `Request.groups` | No | `List[String]` | Optional group tags |
| `Request.params.method`, `path` | Yes | `String` | HTTP method and request path |
| `Request.params.headers` | No | `List[String]` | Optional list of `"Name: Value"` lines |
| `Request.params.body` | No | `String` | Optional request body (defaults to `""`) |

### v1 Legacy Profile (`ProfileBuilder`, Scala-only, deprecated since `1.32.0`)

`ProfileBuilder`, `buildHttpProfileFromYaml`, and `buildHttpProfileFromConf` are deprecated since `1.32.0` in favor of `ProfileBuilderNew`. Package: `org.galaxio.gatling.profile._` and `org.galaxio.gatling.profile.http._` (custom `ProfileConfig` subtypes require `import pureconfig.generic.auto._`).

| Symbol | Role |
|---|---|
| `ProfileConfig` | Base trait (`name: String`, `profile: Seq[RequestConfig]`, `.toRandomScenario: ScenarioBuilder`) |
| `RequestConfig` | Base trait (`toExec: ChainBuilder`, `toTuple: (Double, ChainBuilder)`) |
| `ProfileBuilder[A <: ProfileConfig]` | `.buildFromYaml(path): A` and `.buildFromConf(path): A` via PureConfig |
| `HttpProfileConfig` | Built-in `ProfileConfig` (`name: String`, `profile: List[HttpRequestConfig]`) |
| `HttpRequestConfig` | Built-in `RequestConfig` (`name`, `probability: Double`, `method: HttpMethodConfig`, `url: String`, `body: Option[String]`) |
| `HttpMethodConfig` | Sealed enum: `GET`, `POST`, `PUT`, `DELETE` |
| `buildHttpProfileFromYaml` / `buildHttpProfileFromConf` | Lazy `String => HttpProfileConfig` convenience functions in `profile.http` |
