package org.galaxio.gatling

import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

import scala.reflect.runtime.{universe => ru}

/** Verifies that compiler deprecations introduced or normalized in 1.31.0 carry numeric `since = "1.31.0"` and that APIs
  * without a 1.x replacement remain undeprecated (test-model layer 5).
  *
  * Symbols are resolved reflectively by name so this suite stays free of `@nowarn`.
  */
class DeprecationsSpec extends AnyWordSpec with Matchers {

  import DeprecationsSpec._

  "Scala legacy Redis deprecations" should {

    "mark Redis action classes with since = 1.31.0" in {
      List(
        "org.galaxio.gatling.redis.RedisDelAction",
        "org.galaxio.gatling.redis.RedisSaddAction",
        "org.galaxio.gatling.redis.RedisSremAction",
      ).foreach { className =>
        withClue(s"$className: ") {
          symbolDeprecationSinces(mirror.staticClass(className)) shouldBe List(ExpectedSince)
        }
      }
    }

    "mark legacy RedisActionBuilder case classes and ops methods with since = 1.31.0" in {
      val builderObjType = mirror.staticModule("org.galaxio.gatling.redis.RedisActionBuilder").moduleClass.asClass.toType
      List(
        "RedisDelActionBuilder",
        "RedisSremActionBuilder",
        "RedisSaddActionBuilder",
      ).foreach { className =>
        val symbol = builderObjType.decl(ru.TypeName(className))
        withClue(s"RedisActionBuilder.$className: ") {
          symbolDeprecationSinces(symbol) shouldBe List(ExpectedSince)
        }
      }

      val opsType = builderObjType.decl(ru.TypeName("RedisClientPoolOps")).asClass.toType
      List("DEL", "SREM", "SADD").foreach { methodName =>
        val methods = declaredMethods(opsType, methodName)
        withClue(s"RedisClientPoolOps.$methodName: ") {
          methods should not be empty
          methods.foreach { m =>
            symbolDeprecationSinces(m) shouldBe List(ExpectedSince)
          }
        }
      }
    }
  }

  "Scala legacy ProfileBuilder deprecations" should {

    "mark ProfileBuilder and profile.http loaders with since = 1.31.0" in {
      symbolDeprecationSinces(mirror.staticClass("org.galaxio.gatling.profile.ProfileBuilder")) shouldBe List(ExpectedSince)

      val httpPkgType = mirror.staticModule("org.galaxio.gatling.profile.http.package").moduleClass.asClass.toType
      List("buildHttpProfileFromYaml", "buildHttpProfileFromConf").foreach { memberName =>
        val members = declaredMethods(httpPkgType, memberName)
        withClue(s"profile.http.$memberName: ") {
          members should not be empty
          members.foreach { m =>
            symbolDeprecationSinces(m) shouldBe List(ExpectedSince)
          }
        }
      }
    }
  }

  "Scala legacy feeder deprecations" should {

    "mark all 16 Random*/Regex feeders with since = 1.31.0" in {
      val feeders = List(
        "RandomDateFeeder",
        "RandomDateRangeFeeder",
        "RandomDigitFeeder",
        "RandomJurITNFeeder",
        "RandomKPPFeeder",
        "RandomNatITNFeeder",
        "RandomOGRNFeeder",
        "RandomPANFeeder",
        "RandomPSRNSPFeeder",
        "RandomPhoneFeeder",
        "RandomRangeStringFeeder",
        "RandomRusPassportFeeder",
        "RandomSNILSFeeder",
        "RandomStringFeeder",
        "RandomUUIDFeeder",
        "RegexFeeder",
      )
      feeders.foreach { name =>
        val module = mirror.staticModule(s"org.galaxio.gatling.feeders.$name")
        withClue(s"feeders.$name: ") {
          symbolDeprecationSinces(module) shouldBe List(ExpectedSince)
        }
      }
    }
  }

  "Java facade deprecations" should {

    "mark Feeders.Random*Feeder (except RandomDateRangeFeeder) and RegexFeeder with @Deprecated(since = 1.31.0)" in {
      val feedersClass       = Class.forName("org.galaxio.gatling.javaapi.Feeders")
      val expectedDeprecated = Set(
        "RandomDateFeeder",
        "RandomDigitFeeder",
        "RandomJurITNFeeder",
        "RandomKPPFeeder",
        "RandomNatITNFeeder",
        "RandomOGRNFeeder",
        "RandomPANFeeder",
        "RandomPhoneFeeder",
        "RandomPSRNSPFeeder",
        "RandomRangeStringFeeder",
        "RandomRusPassportFeeder",
        "RandomSNILSFeeder",
        "RandomStringFeeder",
        "RandomUUIDFeeder",
        "RegexFeeder",
      )
      expectedDeprecated.foreach { name =>
        val methods = javaMethods(feedersClass, name)
        withClue(s"javaapi.Feeders.$name: ") {
          methods should not be empty
          methods.foreach { m =>
            javaDeprecationSince(m) shouldBe Some(ExpectedSince)
          }
        }
      }
    }

    "mark deprecated javaapi.utils.RandomDataGenerators methods with @Deprecated(since = 1.31.0)" in {
      val rdgClass           = Class.forName("org.galaxio.gatling.javaapi.utils.RandomDataGenerators")
      val expectedDeprecated = Set(
        "randomString",
        "randomDigit",
        "randomUUID",
        "randomPAN",
        "randomOGRN",
        "randomPSRNSP",
        "randomKPP",
        "randomNatITN",
        "randomJurITN",
        "randomSNILS",
        "randomRusPassport",
        "randomDate",
      )
      expectedDeprecated.foreach { name =>
        val methods = javaMethods(rdgClass, name)
        withClue(s"javaapi.utils.RandomDataGenerators.$name: ") {
          methods should not be empty
          methods.foreach { m =>
            javaDeprecationSince(m) shouldBe Some(ExpectedSince)
          }
        }
      }
    }

    "leave APIs without a 1.x replacement and kept helpers undeprecated" in {
      val feedersClass   = Class.forName("org.galaxio.gatling.javaapi.Feeders")
      val rdgClass       = Class.forName("org.galaxio.gatling.javaapi.utils.RandomDataGenerators")
      val redisPoolClass = Class.forName("org.galaxio.gatling.javaapi.redis.RedisClientPoolJava")
      val simTxClass     = Class.forName("org.galaxio.gatling.javaapi.SimulationWithTransactions")

      List("RandomDateRangeFeeder", "CurrentDateFeeder").foreach { name =>
        val methods = javaMethods(feedersClass, name)
        withClue(s"javaapi.Feeders.$name must not be @Deprecated: ") {
          methods should not be empty
          methods.foreach(m => javaDeprecationSince(m) shouldBe None)
        }
      }

      List("currentDate", "alphanumericString").foreach { name =>
        val methods = javaMethods(rdgClass, name)
        withClue(s"javaapi.utils.RandomDataGenerators.$name must not be @Deprecated: ") {
          methods should not be empty
          methods.foreach(m => javaDeprecationSince(m) shouldBe None)
        }
      }

      val delMethods = javaMethods(redisPoolClass, "DEL")
      delMethods should not be empty
      delMethods.foreach(m => javaDeprecationSince(m) shouldBe None)

      Option(simTxClass.getAnnotation(classOf[java.lang.Deprecated])) shouldBe None
    }
  }
}

object DeprecationsSpec {

  val ExpectedSince: String = "1.31.0"

  val mirror: ru.Mirror = ru.runtimeMirror(getClass.getClassLoader)

  def declaredMethods(owner: ru.Type, name: String): List[ru.MethodSymbol] =
    owner.decl(ru.TermName(name)).alternatives.collect {
      case symbol if symbol.isMethod => symbol.asMethod
    }

  def symbolDeprecationSinces(symbol: ru.Symbol): List[String] = {
    symbol.typeSignature
    symbol.annotations.filter(_.tree.tpe =:= ru.typeOf[deprecated]).map(extractSince)
  }

  private def extractSince(annotation: ru.Annotation): String = {
    import ru._
    val positional = List("message", "since")
    val args       = annotation.tree.children
      .drop(1)
      .zipWithIndex
      .flatMap { case (arg, index) =>
        arg match {
          case NamedArg(Ident(TermName(key)), Literal(Constant(value: String))) => List(key -> value)
          case Literal(Constant(value: String))                                 => positional.lift(index).map(_ -> value).toList
          case _                                                                => Nil
        }
      }
      .toMap
    args.getOrElse("since", "")
  }

  def javaMethods(clazz: Class[_], name: String): List[java.lang.reflect.Method] =
    clazz.getDeclaredMethods.toList.filter(_.getName == name)

  def javaDeprecationSince(method: java.lang.reflect.Method): Option[String] =
    Option(method.getAnnotation(classOf[java.lang.Deprecated])).map(_.since())
}
