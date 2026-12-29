package org.galaxio.gatling.feeders.faker

import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

class FakerBenchmarkSpec extends AnyWordSpec with Matchers {

  "FakerBenchmark hot-path methods" should {
    "produce validly-shaped values" in {
      val bench  = new FakerBenchmark
      bench.fakerLoremWordsSample().split(" ") should have length 50
      val narrow = bench.fakerNarrowLongSample()
      narrow should (be >= 0L and be <= 1_000_000L)
      bench.fakerIpv6Sample().split(":") should have length 8
      bench.fakerEmailSample() should include("@")
    }
  }
}
