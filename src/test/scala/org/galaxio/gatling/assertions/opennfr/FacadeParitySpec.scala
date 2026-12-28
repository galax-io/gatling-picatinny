package org.galaxio.gatling.assertions.opennfr

import io.gatling.core.config.GatlingConfiguration
import org.galaxio.gatling.testutil.LogCapture
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

import scala.jdk.CollectionConverters._

/** The two surfaces build the same assertions (FR-016, test-model layer 6).
  *
  * The Java wrapper cannot be constructed from a core one, so each surface applies the DSL itself. What must hold is that they
  * apply it to the *same decision*: unwrapping the Java assertions must give back exactly the core ones.
  */
class FacadeParitySpec extends AnyWordSpec with Matchers {

  private implicit val configuration: GatlingConfiguration = GatlingConfiguration.loadForTest()

  private val translated = "src/test/resources/opennfr/nfr.yaml"

  "the Java facade and the Scala core" should {

    "build the same assertion values from the same document" in {
      val viaCore   = OpenNfrAssertions.assertionsFrom(translated).toSet
      val viaFacade = JavaRender.assertions(translated).asScala.map(_.asScala()).toSet

      viaFacade shouldBe viaCore
    }

    "render the same assertions for a group-only document, on both surfaces" in {
      val doc = "src/test/resources/opennfr/group-only.yaml"
      JavaRender.assertions(doc).size shouldBe OpenNfrAssertions.assertionsFrom(doc).size
    }

    "warn about the pre-0.19 group metric on both surfaces, naming what to write and when it stops loading" in {
      val doc    = "src/test/resources/opennfr/group-duration-legacy.yaml"
      val logger = "org.galaxio.gatling.assertions"
      val core   = LogCapture.warns(logger)(OpenNfrAssertions.assertionsFrom(doc))
      val java   = LogCapture.warns(logger)(JavaRender.assertions(doc))

      core should have size 1
      core.head should (include("mygroup-itself/p95") and include("loadtest.group.cumulated_duration") and include("2.0.0"))
      java shouldBe core
    }

    "stay silent about a document that uses the current names" in {
      LogCapture.warns("org.galaxio.gatling.assertions")(
        OpenNfrAssertions.assertionsFrom(translated),
      ) shouldBe empty
    }

    "refuse the same document for the same reasons" in {
      // A document that is still refused: the retired metric name, which v0.8.0 dropped outright.
      val doc  = "src/test/resources/opennfr/retired-metric.yaml"
      val core = intercept[OpenNfrException](OpenNfrAssertions.assertionsFrom(doc))
      val java = intercept[OpenNfrException](JavaRender.assertions(doc))

      java.reasons shouldBe core.reasons
    }
  }
}
