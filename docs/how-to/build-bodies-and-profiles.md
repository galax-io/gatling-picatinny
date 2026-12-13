# Build Dynamic Request Bodies and YAML Traffic Profiles

Use this guide when you want to construct escaped JSON/XML bodies with Gatling EL placeholders, send classpath template files, or generate weighted scenarios from YAML/HOCON profile files.

## Build Escaped JSON or XML Payloads Inline

Use `HttpBodyExt` and `Syntax` in Scala (or `TemplateSyntax` in Java/Kotlin) so string literals are escaped automatically while `#{var}` session variables stay intact.

**Scala (`jsonBody` / `xmlBody`):**

```scala
import io.gatling.core.Predef._
import io.gatling.http.Predef._
import org.galaxio.gatling.templates.HttpBodyExt._
import org.galaxio.gatling.templates.Syntax._

val sendOrder = scenario("Orders")
  .exec(
    http("create-order")
      .post("/orders")
      .jsonBody(
        "id" - 23,
        "name",                     // expands to "name": "#{name}"
        "project" - (
          "id" ~ "projectId",       // expands to "id": "#{projectId}"
          "title" - "Alpha \"1\"",  // JSON-escaped
          "tags" > (1, 2, 3),
        ),
        "deleted" - nullVal,
      ),
  )
```

For XML, replace `.jsonBody(...)` with `.xmlBody(...)`.

**Java (`TemplateSyntax`):**

```java
import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;
import static org.galaxio.gatling.javaapi.TemplateSyntax.*;

String json = makeJson(
    field("id", 23),
    sessionVar("name", "name"),
    fieldObj("project",
        sessionVar("id", "projectId"),
        field("title", "Alpha \"1\""),
        fieldArr("tags", 1, 2, 3)
    ),
    fieldNull("deleted")
);

ChainBuilder req = exec(http("create-order").post("/orders").body(StringBody(json)).asJson());
```

## Load Classpath File Templates (Scala-only)

1. Place EL template files under `src/test/resources/templates/` (for example `create_user.json`).
2. Mix `org.galaxio.gatling.templates.Templates` into your scenario or simulation object and call `postTemplate`:

```scala
import io.gatling.core.Predef._
import org.galaxio.gatling.templates.Templates

object UserScenario extends Templates {
  val scn = scenario("Users")
    .exec(postTemplate("create_user", "/users"))
}
```

## Generate a Weighted Scenario from a v2 YAML Profile

1. Create a profile YAML file inside your project directory (for example `src/test/resources/profile.yml`):

```yaml
apiVersion: link.ru/v1alpha1
kind: PerformanceTestProfiles
metadata:
  name: performance-test-profile
  description: Checkout traffic mix
spec:
  profiles:
    - name: maxPerf
      period: 10.05.2022 - 20.05.2022
      protocol: http
      profile:
        - request: get-catalog
          intensity: 200 rph
          groups: ["Catalog"]
          params:
            method: GET
            path: /catalog
        - request: create-order
          intensity: 100 rph
          groups: ["Orders"]
          params:
            method: POST
            path: /orders
            headers:
              - "Content-Type: application/json"
            body: '{"itemId":"#{itemId}"}'
```

2. Pass a **relative path inside your working directory** to `ProfileBuilderNew.buildFromYaml` (absolute paths and `..` traversal are rejected):

```scala
import org.galaxio.gatling.profile._

val scn = ProfileBuilderNew
  .buildFromYaml("src/test/resources/profile.yml")
  .selectProfile("maxPerf")
  .toRandomScenario
```

```java
import org.galaxio.gatling.javaapi.profile.ProfileBuilderNew;

ScenarioBuilder scn = ProfileBuilderNew
    .buildFromYaml("src/test/resources/profile.yml")
    .selectProfile("maxPerf")
    .toRandomScenario();
```

```kotlin
import org.galaxio.gatling.javaapi.profile.ProfileBuilderNew

val scn = ProfileBuilderNew
    .buildFromYaml("src/test/resources/profile.yml")
    .selectProfile("maxPerf")
    .toRandomScenario()
```

For custom protocol profiles using PureConfig (`ProfileBuilder` v1), see the [Templates and Profiles Reference](../reference/templates-and-profiles.md).
