# Profile

Gatling Picatinny loads weighted HTTP request mixes from configuration files
and converts them into Gatling `randomSwitch` scenarios. It provides
`ProfileBuilderNew` for v2 YAML manifests across Scala, Java, and Kotlin, plus
the legacy `ProfileBuilder` for v1 HOCON or YAML files in Scala.

## V2 YAML profiles with `ProfileBuilderNew`

`ProfileBuilderNew` reads a Kubernetes-style `PerformanceTestProfiles` YAML
manifest containing one or more named HTTP profiles, converts each request's
`intensity` (supporting `rps`, `rpm`, and `rph`) into relative switch weights,
and builds a Gatling `ScenarioBuilder`.

Define a profile manifest inside your project directory, for example
`src/test/resources/profile.yml`:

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
        - request: create-order
          intensity: 100 rph
          groups: ["Orders"]
          params:
            method: POST
            path: /api/orders
            headers:
              - 'Content-Type: application/json'
              - 'Connection: keep-alive'
            body: '{"item": "book"}'
        - request: get-order
          intensity: 200 rph
          groups: ["Orders", "Read"]
          params:
            method: GET
            path: /api/orders/1
```

Optional request fields are `groups`, `headers`, and `body`. Missing required
fields, unknown profile names, malformed headers (any entry not formatted as
`Name: Value`), and paths that are absolute or traverse outside the working
directory (`user.dir`) throw `ProfileBuilderException` (or
`NoSuchElementException` for an unknown profile name in Scala).

Load the YAML file and convert the selected profile into a Gatling scenario.

Scala:

```scala
import io.gatling.core.Predef._
import org.galaxio.gatling.profile.ProfileBuilderNew

class ProfileSimulation extends Simulation {
  val scn = ProfileBuilderNew
    .buildFromYaml("src/test/resources/profile.yml")
    .selectProfile("maxPerf")
    .toRandomScenario

  setUp(
    scn.inject(atOnceUsers(10)).protocols(httpProtocol),
  ).maxDuration(10)
}
```

Java:

```java
import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;
import org.galaxio.gatling.javaapi.profile.ProfileBuilderNew;

import static io.gatling.javaapi.core.CoreDsl.atOnceUsers;

public class ProfileSimulation extends Simulation {
  public static ScenarioBuilder scn = ProfileBuilderNew
      .buildFromYaml("src/test/resources/profile.yml")
      .selectProfile("maxPerf")
      .toRandomScenario();

  {
    setUp(
        scn.injectOpen(atOnceUsers(1))
    ).protocols(httpProtocol);
  }
}
```

Kotlin:

```kotlin
import io.gatling.javaapi.core.CoreDsl.atOnceUsers
import io.gatling.javaapi.core.ScenarioBuilder
import io.gatling.javaapi.core.Simulation
import org.galaxio.gatling.javaapi.profile.ProfileBuilderNew

class ProfileSimulation : Simulation() {
  val scn: ScenarioBuilder = ProfileBuilderNew
    .buildFromYaml("src/test/resources/profile.yml")
    .selectProfile("maxPerf")
    .toRandomScenario()

  init {
    setUp(
      scn.injectOpen(atOnceUsers(1)),
    ).protocols(httpProtocol)
  }
}
```

## V1 HOCON and YAML profiles with `ProfileBuilder`

`ProfileBuilder[HttpProfileConfig]` is a Scala-only PureConfig loader supporting
both `.conf` (HOCON via `buildFromConf`) and `.yml` (YAML via `buildFromYaml`).
You can also extend the `ProfileConfig` and `RequestConfig` traits to model
custom non-HTTP protocols.

HOCON (`profile.conf`):

```hocon
{
  name: test-profile
  profile: [
    {
      name: request-a
      url: "http://test.url"
      probability: 50.0
      method: get
    },
    {
      name: request-b
      url: "http://test.url"
      probability: 50.0
      method: post
      body: "{\"id\": \"1\"}"
    }
  ]
}
```

YAML (`profile.yml`):

```yaml
name: test-profile
profile:
  - name: request-a
    url: "http://test.url"
    probability: 50
    method: get
  - name: request-b
    url: "http://test.url"
    probability: 50
    method: post
    body: "{\"id\": \"1\"}"
```

Load the v1 config with `org.galaxio.gatling.profile._`,
`org.galaxio.gatling.profile.http._`, and `pureconfig.generic.auto._` in scope:

```scala
import io.gatling.core.Predef._
import org.galaxio.gatling.config.SimulationConfig._
import org.galaxio.gatling.profile._
import org.galaxio.gatling.profile.http._
import pureconfig.generic.auto._

class LegacyProfileSimulation extends Simulation {
  val httpProtocol = http.baseUrl(baseUrl)
  val config: HttpProfileConfig =
    new ProfileBuilder[HttpProfileConfig].buildFromYaml("src/test/resources/profile.yml")
  val scn = config.toRandomScenario

  setUp(
    scn.inject(atOnceUsers(10)).protocols(httpProtocol),
  ).maxDuration(10)
}
```

## Next steps

Pair weighted profiles with shared configuration and NFR assertions:

- Configure shared `baseUrl` and `intensity` parameters in
  [Configuration](configuration.md).
- Assert latency targets against profile requests in
  [OpenNFR assertions](opennfr.md).
