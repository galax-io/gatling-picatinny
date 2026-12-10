# How to Build Request Templates and Load YAML/HOCON Profiles

Use this guide when you want to construct JSON or XML request bodies with automatic character escaping and Gatling EL interpolation, post body templates from classpath files, or generate weighted `randomSwitch` scenarios from YAML or HOCON profile files.

For full operator and schema details, see the [Templates & Profile Reference](../reference/jwt-templates-profile-transactions.md#templates).

## Build dynamic JSON and XML request bodies

Picatinny escapes JSON (`"`, `\`, and C0 control characters including `\n`, `\r`, `\t`, `\b`, `\f`) and XML (`&`, `<`, `>`, `"`, `'`) automatically while preserving Gatling EL expressions (`#{varName}`).

### Scala (`HttpBodyExt` + `Syntax`)

`jsonBody` and `xmlBody` attach the body to an `HttpRequestBuilder` and set `Content-Type` to `application/json` (`.asJson`) or `application/xml` (`.asXml`):

```scala
import io.gatling.core.Predef._
import io.gatling.http.Predef._
import org.galaxio.gatling.templates.HttpBodyExt._
import org.galaxio.gatling.templates.Syntax._

val sendJson = scenario("Post JSON").exec(
  http("PostData")
    .post("/items")
    .jsonBody(
      "id" - 23,
      "name",                             // session variable #{name}
      "project" - (
        "id" ~ "projectId",               // session variable #{projectId}
        "title" - "Super Project",
        "sub" > (1, 2, 3, 4, 5, 6),
      ),
      "deleted" - nullVal,
    ),
)

val sendXml = scenario("Post XML").exec(
  http("PostXml")
    .post("/items")
    .xmlBody(
      "id" - 23,
      "name" ~ "userName",
      "tags" > ("alpha", "beta"),
    ),
)
```

### Java (`TemplateSyntax`)

```java
import static io.gatling.javaapi.core.CoreDsl.StringBody;
import static io.gatling.javaapi.http.HttpDsl.http;
import static org.galaxio.gatling.javaapi.TemplateSyntax.*;

String json = makeJson(
    field("id", 23),
    sessionVar("name", "name"),
    fieldObj("project",
        sessionVar("id", "projectId"),
        field("title", "Super Project"),
        fieldArr("sub", 1, 2, 3, 4, 5, 6)
    ),
    fieldNull("deleted")
);

String xml = makeXml(
    field("id", 23),
    sessionVar("name", "userName"),
    fieldArr("tags", "alpha", "beta")
);

// Attach to a Gatling request:
http("PostData").post("/items").body(StringBody(json)).asJson();
```

### Kotlin (`TemplateSyntax`)

```kotlin
import io.gatling.javaapi.core.CoreDsl.StringBody
import io.gatling.javaapi.http.HttpDsl.http
import org.galaxio.gatling.javaapi.TemplateSyntax.*

val json = makeJson(
    field("id", 23),
    sessionVar("name", "name"),
    fieldObj("project",
        sessionVar("id", "projectId"),
        field("title", "Super Project"),
        fieldArr("sub", 1, 2, 3, 4, 5, 6),
    ),
    fieldNull("deleted"),
)

http("PostData").post("/items").body(StringBody(json)).asJson()
```

## Send classpath file templates (`Templates`, Scala-only)

Place template files (supporting Gatling EL) under `src/test/resources/templates/` (or `src/main/resources/templates/`), mix `org.galaxio.gatling.templates.Templates` into your scenario or simulation, and call `postTemplate(templateNameWithoutExtension, targetUrl)`:

```scala
import io.gatling.core.Predef._
import org.galaxio.gatling.templates.Templates

class SampleScenario extends Templates {
  val sendTemplates = scenario("Templates scenario")
    .exec(postTemplate("example_template1", "/post_route"))
    .exec(postTemplate("example_template2", "/post_route"))
}
```

Templates are discovered lazily from the classpath (working both from directories and inside packaged JARs). If no `templates/` directory exists on the classpath, the first access throws `IllegalStateException`; an unknown template name throws `NoSuchElementException` listing the available names.

## Load weighted HTTP scenarios from YAML (`ProfileBuilderNew`)

Define one or more named traffic profiles in a YAML file inside your project working directory (for example `src/test/resources/profile.yml`):

```yaml
apiVersion: link.ru/v1alpha1
kind: PerformanceTestProfiles
metadata:
  name: performance-test-profile
  description: performance test profile
spec:
  profiles:
    - name: maxPerf
      period: 10.05.2022 - 20.05.2022
      protocol: http
      profile:
        - request: request-1
          intensity: 100 rph
          groups: ["Group1"]
          params:
            method: POST
            path: /test/a
            headers:
              - 'Content-Type: application/json'
              - 'Connection: keep-alive'
            body: '{"a": "b"}'
        - request: request-2
          intensity: 200 rph
          groups: ["Group1", "Group2"]
          params:
            method: GET
            path: /test/b
            body: '{"c": "d"}'
```

Load the profile and turn it into a `randomSwitch` scenario weighted by each request's `intensity`:

### Scala

```scala
import io.gatling.core.Predef._
import org.galaxio.gatling.profile.ProfileBuilderNew

val scn = ProfileBuilderNew
  .buildFromYaml("src/test/resources/profile.yml")
  .selectProfile("maxPerf")
  .toRandomScenario
```

### Java

```java
import io.gatling.javaapi.core.ScenarioBuilder;
import org.galaxio.gatling.javaapi.profile.ProfileBuilderNew;

ScenarioBuilder scn = ProfileBuilderNew
    .buildFromYaml("src/test/resources/profile.yml")
    .selectProfile("maxPerf")
    .toRandomScenario();
```

### Kotlin

```kotlin
import io.gatling.javaapi.core.ScenarioBuilder
import org.galaxio.gatling.javaapi.profile.ProfileBuilderNew

val scn: ScenarioBuilder = ProfileBuilderNew
    .buildFromYaml("src/test/resources/profile.yml")
    .selectProfile("maxPerf")
    .toRandomScenario()
```

> **Path containment:** `ProfileBuilderNew.buildFromYaml` accepts only relative paths within `user.dir`; absolute paths or `..` segments escaping the project root throw `ProfileBuilderException`.

## Load legacy v1 HOCON/YAML profiles (`ProfileBuilder`, Scala-only)

For legacy PureConfig-based profiles (`HttpProfileConfig`), supply `name` and `profile` entries with `probability`, `method` (`get`, `post`, `put`, `delete`), `url`, and optional `body`:

```scala
import org.galaxio.gatling.profile._
import org.galaxio.gatling.profile.http._
import pureconfig.generic.auto._

val config = new ProfileBuilder[HttpProfileConfig].buildFromYaml("src/test/resources/profile-v1.yml")
// or .buildFromConf("src/test/resources/profile-v1.conf") for HOCON
val scn = config.toRandomScenario
```
