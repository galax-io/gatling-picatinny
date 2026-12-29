package org.galaxio.gatling.jmh

import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

import java.io.File
import scala.io.Source
import scala.util.Using

/** Guards benchmark placement and naming: benchmarks live in the unaggregated `benchmarks` subproject so they can never enter
  * coverage denominators or published artifacts, and every benchmark file carries the `Benchmark` marker.
  */
class BenchmarkNamingSpec extends AnyWordSpec with Matchers {

  private val Marker = "Benchmark"

  private def scalaSourcesUnder(dir: File): List[File] =
    Option(dir.listFiles()).toList.flatten.flatMap {
      case d if d.isDirectory                => scalaSourcesUnder(d)
      case f if f.getName.endsWith(".scala") => List(f)
      case _                                 => Nil
    }

  private def read(f: File): String =
    Using(Source.fromFile(f, "UTF-8"))(_.mkString).getOrElse(fail(s"cannot read $f"))

  private def isBenchmarkSource(f: File): Boolean =
    read(f).contains("extends JmhBenchmark") || f.getName == "JmhBenchmark.scala"

  private lazy val leakedSources: List[File] =
    scalaSourcesUnder(new File("src/main/scala")).filter(isBenchmarkSource)

  private lazy val benchmarkSources: List[File] =
    scalaSourcesUnder(new File("benchmarks/src/main/scala")).filter(isBenchmarkSource)

  "the benchmark layout and naming convention" should {

    "keep src/main/scala free of benchmark sources" in {
      withClue(s"benchmark sources leaked into src/main/scala: ${leakedSources.map(_.getPath).mkString(", ")}\n") {
        leakedSources shouldBe empty
      }
    }

    "find the benchmarks under benchmarks/src/main/scala so the guard cannot pass vacuously" in {
      withClue("no benchmark sources found under benchmarks/src/main/scala — the guard would be meaningless\n") {
        benchmarkSources.size should be >= 4
      }
    }

    "hold for every benchmark source" in {
      val offenders = benchmarkSources.filterNot(_.getName.contains(Marker))
      withClue(s"benchmark sources missing the `$Marker` marker: ${offenders.map(_.getName).mkString(", ")}\n") {
        offenders shouldBe empty
      }
    }

    "reject a name without the marker" in {
      "CookieParserPerf.scala".contains(Marker) shouldBe false
      "CookieParserBenchmark.scala".contains(Marker) shouldBe true
    }

    "match the marker anywhere in the name, not only as a suffix" in {
      "BenchmarkSupport.scala".contains(Marker) shouldBe true
    }
  }
}
