# Transactions

Transactions let you measure the total duration of a multi-step action chain
(including Gatling `pause` durations) under a single named metric. Unlike
Gatling groups, which exclude pauses by default, a transaction records elapsed
time from `startTransaction` to `endTransaction`.

<!-- prettier-ignore -->
> [!IMPORTANT]
> Your simulation class must extend `SimulationWithTransactions` instead of
> Gatling's `Simulation`. Calling `startTransaction` or `endTransaction` on a
> plain `Simulation` fails because `TransactionsProtocol` is injected by
> `SimulationWithTransactions.setUp`.

## Import transactions

Import the transaction DSL and base simulation class for your language.

Scala:

```scala
import org.galaxio.gatling.transactions.Predef._
```

Java:

```java
import org.galaxio.gatling.javaapi.SimulationWithTransactions;
import static org.galaxio.gatling.javaapi.Transactions.*;
```

Kotlin:

```kotlin
import org.galaxio.gatling.javaapi.SimulationWithTransactions
import org.galaxio.gatling.javaapi.Transactions.*
```

## Track a transaction in a scenario

Start and end a transaction with matching names. Both `startTransaction` and
`endTransaction` accept Gatling EL expressions in the transaction name, and
`endTransaction` accepts an optional explicit `stopTime` (epoch milliseconds) if
you need to close a transaction at a custom timestamp.

Scala:

```scala
class CheckoutSimulation extends SimulationWithTransactions {
  val scn = scenario("Checkout")
    .exec(Actions.createEntity())
    .startTransaction("checkout")
    .doWhile(_("i").as[Int] < 10)(
      feed(feeder)
        .exec(Actions.insertTest())
        .pause(2)
        .exec(Actions.selectTest()),
    )
    .endTransaction("checkout")
    .exec(Actions.batchTest())
}
```

Java:

```java
public final class CheckoutSimulation extends SimulationWithTransactions {
    {
        var scn = scenario("Checkout")
            .exec(Actions.createEntity())
            .exec(startTransaction("checkout"))
            .exec(Actions.insertTest())
            .pause(2)
            .exec(Actions.selectTest())
            .exec(endTransaction("checkout"))
            .exec(Actions.batchTest());

        setUp(scn.injectOpen(atOnceUsers(1))).protocols(httpProtocol);
    }
}
```

Kotlin:

```kotlin
class CheckoutSimulation : SimulationWithTransactions() {
    init {
        val scn = scenario("Checkout")
            .exec(Actions.createEntity())
            .exec(startTransaction("checkout"))
            .exec(Actions.insertTest())
            .pause(2)
            .exec(Actions.selectTest())
            .exec(endTransaction("checkout"))
            .exec(Actions.batchTest())

        setUp(scn.injectOpen(atOnceUsers(1))).protocols(httpProtocol)
    }
}
```

`SimulationWithTransactions` also exposes overridable `before()` and `after()`
lifecycle methods (`override def after(): Unit` in Scala, `public void after()`
in Java, `override fun after()` in Kotlin).

## Full runnable simulations

You can review complete simulations extending `SimulationWithTransactions` in
the example projects:

- Scala:
  [`Debug.scala`](../examples/scala-sbt-example/src/test/scala/org/galaxio/performance/picatinny/Debug.scala)
  and
  [`TransactionScenario.scala`](../examples/scala-sbt-example/src/test/scala/org/galaxio/performance/picatinny/scenarios/TransactionScenario.scala)
- Java:
  [`Debug.java`](../examples/java-maven-example/src/test/java/org/galaxio/performance/picatinny/Debug.java)
- Kotlin:
  [`Debug.kt`](../examples/kotlin-gradle-example/src/gatling/kotlin/org/galaxio/performance/picatinny/Debug.kt)

## Next steps

Run the example simulations or add automated pass/fail assertions:

- Learn how to generate and run the example simulations in
  [Examples and testing](examples.md).
- Assert percentile and error-rate budgets on your scenarios in
  [OpenNFR assertions](opennfr.md).
