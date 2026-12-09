package org.galaxio.gatling.feeders.faker

import _root_.br.com.caelum.stella.validation.{CNPJValidator => StellaCnpj, CPFValidator => StellaCpf}
import org.galaxio.gatling.feeders.LuhnValidator
import org.galaxio.gatling.feeders.faker.Predef._
import org.galaxio.gatling.testutil.LocaleFixture
import org.galaxio.gatling.utils.phone.PhoneFormat
import org.scalacheck.Gen
import org.scalatest.Outcome
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.scalacheck.ScalaCheckDrivenPropertyChecks

import java.time.format.DateTimeFormatter
import java.time.temporal.{ChronoUnit, UnsupportedTemporalTypeException}
import java.time.{LocalDate, LocalDateTime, ZoneId}
import java.util.concurrent.{CountDownLatch, Executors, TimeUnit}
import scala.concurrent.duration._
import scala.concurrent.{Await, ExecutionContext, ExecutionContextExecutorService, Future}

class GeneratedFeederSpec extends AnyWordSpec with Matchers with ScalaCheckDrivenPropertyChecks {

  private val sampleCount = 50

  // Faker case-folds with the JVM default locale. A LocaleFixture window opened by another suite while a test runs changes
  // that default under it: between a production call and the reference it is compared with (the e-mail normalisation test),
  // or around a generator whose output is format-checked (postal codes, passport numbers). Every test therefore runs holding
  // the fixture's lock; see LocaleFixture.
  override def withFixture(test: NoArgTest): Outcome =
    LocaleFixture.withStableDefault(super.withFixture(test))

  "A test in this suite" should {
    "run with the default locale held steady, whatever other suites do" in {
      Thread.holdsLock(LocaleFixture) shouldBe true
    }
  }

  "GeneratedFeeder" should {
    "create a heterogeneous Gatling feeder from generators" in {
      val feeder = GeneratedFeeder(
        "email"  -> Faker.internet.email(),
        "amount" -> Faker.finance.amount(BigDecimal(10), BigDecimal(20)),
        "active" -> Faker.number.boolean,
      )

      val record = feeder.next()

      record("email") shouldBe a[String]
      record("amount") shouldBe a[BigDecimal]
      record("active") shouldBe a[java.lang.Boolean]
    }

    "produce multiple distinct records" in {
      val feeder  = GeneratedFeeder("id" -> Faker.uuid.string)
      val records = (1 to sampleCount).map(_ => feeder.next()("id").toString)

      records.distinct.size should be > 1
    }

    "reject empty field list" in {
      assertThrows[IllegalArgumentException] {
        GeneratedFeeder()
      }
    }

    "support dependent fields through record generators" in {
      val userRecord = for {
        gender <- Faker.person.gender()
        name   <- Faker.person.fullName(gender)
        email  <- Faker.internet.email(name, "example.com")
      } yield Map("gender" -> gender.value, "name" -> name, "email" -> email)

      val record = GeneratedFeeder.records(userRecord).next()

      record("name").toString should not be empty
      record("email").toString should endWith("@example.com")
    }

    "build single-field typed feeder" in {
      val feeder     = GeneratedFeeder.single("n", Faker.number.int(1, 10))
      val record     = feeder.next()
      val value: Int = record("n") // Record[Int]: the value is statically typed, no cast needed
      value should (be >= 1 and be <= 10)
    }

    "reject empty field name" in {
      assertThrows[IllegalArgumentException] {
        GeneratedFeeder.single("", Faker.uuid.string)
      }
    }
  }

  "Generator" should {
    "map preserves laziness" in {
      val gen    = Faker.number.int(1, 100).map(_ * 2)
      val values = (1 to sampleCount).map(_ => gen.sample())
      values.distinct.size should be > 1
      all(values) should (be >= 2 and be <= 200)
    }

    "flatMap chains generators correctly" in {
      forAll(Gen.choose(1, 10)) { n =>
        val s = Faker.number.int(1, n).flatMap(i => Faker.string.alphabetic(i)).sample()
        s.length should (be >= 1 and be <= n)
      }
    }

    "zip combines two generators" in {
      val gen    = Faker.number.int(0, 100).zip(Faker.number.boolean)
      val (n, b) = gen.sample()
      n should (be >= 0 and be <= 100)
      b shouldBe a[java.lang.Boolean]
    }

    "const always returns same value" in {
      forAll(Gen.alphaNumStr) { s =>
        Generator.const(s).sample() shouldBe s
      }
    }

    "filter retries until predicate matches" in {
      val even = Faker.number.int(1, 100).filter(_ % 2 == 0)
      (1 to sampleCount).foreach { _ =>
        even.sample() % 2 shouldBe 0
      }
    }

    "toString is readable" in {
      Generator.const(42).toString shouldBe "Generator(<lazy>)"
    }

    "withFilter supports for-comprehension guards" in {
      val gen = for { n <- Faker.number.int(0, 10) if n >= 5 } yield n
      (1 to sampleCount).foreach { _ =>
        gen.sample() should be >= 5
      }
    }
  }

  "Collection syntax" should {
    "convert collections into Gatling-compatible records" in {
      val records = List("RU", "AR", "BR").toFeeder("country")

      records shouldBe Vector(
        Map("country" -> "RU"),
        Map("country" -> "AR"),
        Map("country" -> "BR"),
      )
    }

    "convert domain objects into records" in {
      final case class User(id: String, email: String)

      val records = List(User("1", "a@example.com")).toFeeder(user => Map("id" -> user.id, "email" -> user.email))

      records.head shouldBe Map("id" -> "1", "email" -> "a@example.com")
    }

    "convert single map to one-record feeder" in {
      val records = Map("key" -> "value").toSingleRecordFeeder
      records should have size 1
      records.head shouldBe Map("key" -> "value")
    }

    "reject materializing an empty collection" in {
      assertThrows[IllegalArgumentException] {
        Vector.empty[String].toFeeder("country")
      }
    }
  }

  "Feeder enrichment syntax" should {
    "add generated fields to an existing feeder" in {
      val existing = Iterator.single(Map("id" -> "42"))
      val enriched = existing.withGenerated("traceId", Faker.uuid.string)

      val record = enriched.next()

      record("id") shouldBe "42"
      record("traceId").toString should fullyMatch regex "[a-f0-9\\-]{36}"
    }

    "add several generated fields to an existing feeder" in {
      val existing = Iterator.single(Map("id" -> "42"))
      val enriched = existing.withGenerated(
        "active"   -> Generator.const(true),
        "currency" -> Generator.const("USD"),
      )

      enriched.next() shouldBe Map("id" -> "42", "active" -> true, "currency" -> "USD")
    }

    "widen typed feeder records safely in withGenerated" in {
      val stringFeeder: Iterator[Map[String, String]] = Iterator.single(Map("name" -> "alice"))
      val enriched                                    = GeneratedFeeder.withGenerated(stringFeeder, "score", Generator.const(42))

      val record = enriched.next()
      record("name") shouldBe "alice"
      record("score") shouldBe 42
    }

    "rename feeder keys" in {
      val feeder  = Iterator.single(Map("old_name" -> "value"))
      val renamed = feeder.rename("old_name", "new_name")
      val record  = renamed.next()

      record should contain key "new_name"
      record should not contain key("old_name")
      record("new_name") shouldBe "value"
    }

    "rename non-existent key is no-op" in {
      val feeder = Iterator.single(Map("key" -> "value"))
      val result = feeder.rename("missing", "new").next()
      result shouldBe Map("key" -> "value")
    }

    "rename several feeder keys" in {
      val feeder = Iterator.single(Map("first_name" -> "Ada", "last_name" -> "Lovelace", "age" -> 36))
      val result = feeder.renameKeys(Map("first_name" -> "firstName", "last_name" -> "lastName")).next()

      result shouldBe Map("firstName" -> "Ada", "lastName" -> "Lovelace", "age" -> 36)
    }

    "prefix all keys" in {
      val feeder   = Iterator.single(Map("name" -> "Alice", "age" -> 30))
      val prefixed = feeder.prefixKeys("user_")
      val record   = prefixed.next()

      record should contain key "user_name"
      record should contain key "user_age"
      record should not contain key("name")
    }

    "suffix all keys" in {
      val feeder = Iterator.single(Map("name" -> "Alice", "age" -> 30))
      val record = feeder.suffixKeys("_value").next()

      record shouldBe Map("name_value" -> "Alice", "age_value" -> 30)
    }

    "drop selected keys" in {
      val feeder = Iterator.single(Map("id" -> "42", "debug" -> true, "email" -> "a@example.com"))
      feeder.dropKeys("debug").next() shouldBe Map("id" -> "42", "email" -> "a@example.com")
    }

    "select keys across mixed, absent, and empty selections" in {
      val records  = Iterator(
        Map[String, Any]("id" -> "1", "debug" -> true, "email" -> "a@x.com"),
        Map[String, Any]("id" -> "2"),
        Map.empty[String, Any],
      )
      val selected = records.selectKeys("id", "email", "missing")
      selected.next() shouldBe Map("id" -> "1", "email" -> "a@x.com")
      selected.next() shouldBe Map("id" -> "2")
      selected.next() shouldBe Map.empty[String, Any]
      Iterator.single(Map[String, Any]("k" -> 1)).selectKeys().next() shouldBe Map.empty[String, Any]
    }

    "keep transform chains stable across heterogeneous records incl. suffix and empty affixes" in {
      val records = Iterator(
        Map[String, Any]("id" -> "1", "name" -> "Ada", "debug" -> true),
        Map[String, Any]("id" -> "2", "role" -> "admin"),
        Map.empty[String, Any],
      )
      val out     = records
        .selectKeys("id", "name", "role")
        .prefixKeys("u_")
        .withDefaults("u_name" -> "n/a", "u_role" -> "user")
      out.next() shouldBe Map("u_id" -> "1", "u_name" -> "Ada", "u_role" -> "user")
      out.next() shouldBe Map("u_id" -> "2", "u_name" -> "n/a", "u_role" -> "admin")
      out.next() shouldBe Map("u_name" -> "n/a", "u_role" -> "user")

      Iterator.single(Map[String, Any]("k" -> 1)).suffixKeys("_x").next() shouldBe Map("k_x" -> 1)
      Iterator.single(Map[String, Any]("k" -> 1)).prefixKeys("").next() shouldBe Map("k" -> 1)
      Iterator.single(Map[String, Any]("k" -> 1)).suffixKeys("").next() shouldBe Map("k" -> 1)
    }

    "select selected keys" in {
      val feeder = Iterator.single(Map("id" -> "42", "debug" -> true, "email" -> "a@example.com"))
      feeder.selectKeys("id", "email").next() shouldBe Map("id" -> "42", "email" -> "a@example.com")
    }

    "add defaults without overriding existing values" in {
      val feeder = Iterator.single(Map("currency" -> "EUR"))
      feeder.withDefaults("currency" -> "USD", "active" -> true).next() shouldBe Map("currency" -> "EUR", "active" -> true)
    }

    "fill defaults per record with record-wins, absent-fills, and duplicate-default-last-wins semantics" in {
      val out = Iterator(
        Map[String, Any]("currency" -> "EUR"),
        Map.empty[String, Any],
      ).withDefaults("currency" -> "USD", "active" -> true, "active" -> false)
      out.next() shouldBe Map("currency" -> "EUR", "active" -> false)
      out.next() shouldBe Map("currency" -> "USD", "active" -> false)
    }

    "require keys before records are consumed by scenarios" in {
      val valid = Iterator.single(Map("id" -> "42", "email" -> "a@example.com")).requireKeys("id", "email")
      valid.next() shouldBe Map("id" -> "42", "email" -> "a@example.com")

      assertThrows[IllegalArgumentException] {
        Iterator.single(Map("id" -> "42")).requireKeys("id", "email").next()
      }
    }

    "apply record transformation" in {
      val feeder = Iterator.single(Map("x" -> 1, "y" -> 2))
      val mapped = feeder.mapRecord { r =>
        val sum = (r("x"), r("y")) match {
          case (x: Int, y: Int) => x + y
          case other            => fail(s"expected Int pair, got: $other")
        }
        r + ("sum" -> sum)
      }
      val record = mapped.next()

      record("sum") shouldBe 3
    }

    "take finite records" in {
      forAll(Gen.choose(0, 100)) { n =>
        val records = Iterator.continually(Map("n" -> 1)).takeRecords(n)
        records should have size n
      }
    }

    "takeRecords rejects negative" in {
      assertThrows[IllegalArgumentException] {
        Iterator.continually(Map("n" -> 1)).takeRecords(-1)
      }
    }

    "expose the generated alias for named construction" in {
      GeneratedFeeder.generated("id" -> Generator.const("42")).next() shouldBe Map("id" -> "42")
    }

    "reject empty field name when enriching a feeder" in {
      assertThrows[IllegalArgumentException] {
        GeneratedFeeder.withGenerated(Iterator.single(Map("a" -> 1)), "", Generator.const(1))
      }
    }

    "reject enrichment without fields" in {
      assertThrows[IllegalArgumentException] {
        GeneratedFeeder.withGenerated(Iterator.single(Map("a" -> 1)))
      }
    }
  }

  "Faker.number" should {
    "generate ints within range" in {
      forAll(Gen.choose(-1000, 1000), Gen.choose(0, 2000)) { (base, span) =>
        whenever(span > 0) {
          val min = base
          val max = base + span
          val v   = Faker.number.int(min, max).sample()
          v should (be >= min and be <= max)
        }
      }
    }

    "handle min == max for int" in {
      forAll(Gen.choose(-100, 100)) { n =>
        Faker.number.int(n, n).sample() shouldBe n
      }
    }

    "handle Int.MaxValue as an inclusive upper bound" in {
      (1 to sampleCount).foreach { _ =>
        val v = Faker.number.int(Int.MaxValue - 10, Int.MaxValue).sample()
        v should (be >= Int.MaxValue - 10 and be <= Int.MaxValue)
      }
    }

    "reject min > max for int" in {
      assertThrows[IllegalArgumentException] {
        Faker.number.int(10, 5)
      }
    }

    "generate longs within range" in {
      forAll(Gen.choose(0L, 10000L)) { span =>
        whenever(span > 0) {
          val v = Faker.number.long(0L, span).sample()
          v should (be >= 0L and be <= span)
        }
      }
    }

    "handle Long.MaxValue as an inclusive upper bound" in {
      (1 to sampleCount).foreach { _ =>
        val v = Faker.number.long(Long.MaxValue - 10L, Long.MaxValue).sample()
        v should (be >= Long.MaxValue - 10L and be <= Long.MaxValue)
      }
    }

    "correctly generate longs when range is wider than Long.MaxValue" in {
      val minOffset = Long.MinValue
      val maxOffset = -1L
      (1 to sampleCount).foreach { _ =>
        val v = Faker.number.long(minOffset, maxOffset).sample()
        v should (be >= minOffset and be <= maxOffset)
      }

      val minOffset2 = Long.MinValue + 1
      val maxOffset2 = 100L
      (1 to sampleCount).foreach { _ =>
        val v = Faker.number.long(minOffset2, maxOffset2).sample()
        v should (be >= minOffset2 and be <= maxOffset2)
      }

      val minOffset3 = Long.MinValue
      val maxOffset3 = Long.MaxValue
      val samples    = (1 to sampleCount).map { _ =>
        Faker.number.long(minOffset3, maxOffset3).sample()
      }
      samples.exists(_ > 0) shouldBe true
      samples.exists(_ < 0) shouldBe true
    }

    "keep long narrow/wide classification equivalent to the arbitrary-precision reference" in {
      // Executable form of the research R2 equivalence proof: the Long-span predicate used by
      // nextLongInclusive must agree with a BigInt-width reference on every (min, max) pair,
      // with the boundary at mathematical distance == Long.MaxValue falling on the wide side.
      def referenceIsNarrow(min: Long, max: Long): Boolean =
        BigInt(max) - BigInt(min) + 1 <= BigInt(Long.MaxValue)
      def spanIsNarrow(min: Long, max: Long): Boolean      = {
        val span = max - min
        span >= 0 && span < Long.MaxValue
      }
      val corners                                          =
        Seq(
          Long.MinValue,
          Long.MinValue + 1,
          Long.MinValue + 2,
          -2L,
          -1L,
          0L,
          1L,
          2L,
          Long.MaxValue - 2,
          Long.MaxValue - 1,
          Long.MaxValue,
        )
      for {
        min <- corners
        max <- corners
        if min <= max
      } withClue(s"($min, $max): ") {
        spanIsNarrow(min, max) shouldBe referenceIsNarrow(min, max)
      }
      forAll(Gen.choose(Long.MinValue, Long.MaxValue), Gen.choose(Long.MinValue, Long.MaxValue)) { (a, b) =>
        val min = math.min(a, b)
        val max = math.max(a, b)
        spanIsNarrow(min, max) shouldBe referenceIsNarrow(min, max)
      }
    }

    "respect inclusive bounds at classification-boundary long ranges" in {
      val boundaryRanges = Seq(
        (0L, Long.MaxValue - 1),        // widest narrow range: sampling bound == Long.MaxValue
        (-1L, Long.MaxValue - 1),       // distance exactly Long.MaxValue — must take the wide path
        (Long.MinValue, -2L),           // wide path with negative max: upper bound must hold too (#300)
        (Long.MinValue, Long.MaxValue), // full range
        (7L, 7L),                       // equal bounds — deterministic
      )
      boundaryRanges.foreach { case (min, max) =>
        (1 to 1000).foreach { _ =>
          val v = Faker.number.long(min, max).sample()
          withClue(s"[$min, $max] produced $v: ") {
            v should (be >= min and be <= max)
          }
        }
      }
    }

    "reach both endpoints of a tiny long range" in {
      val seen = (1 to 1000).map(_ => Faker.number.long(0L, 1L).sample()).toSet
      seen shouldBe Set(0L, 1L)
    }

    "generate doubles within range" in {
      forAll(Gen.choose(0.0, 1000.0)) { max =>
        whenever(max > 0.01) {
          val v = Faker.number.double(0.0, max).sample()
          v should (be >= 0.0 and be < max)
        }
      }
    }

    "generate floats within range" in {
      (1 to sampleCount).foreach { _ =>
        val v = Faker.number.float(0.0f, 1.0f).sample()
        v should (be >= 0.0f and be < 1.0f)
      }
    }

    "sample booleans without error" in {
      val values = (1 to sampleCount).map(_ => Faker.number.boolean.sample())
      values.size shouldBe sampleCount
    }

    "generate bytes within range" in {
      (1 to sampleCount).foreach { _ =>
        val v = Faker.number.byte(0, 100).sample()
        v should (be >= 0.toByte and be <= 100.toByte)
      }
    }

    "generate shorts within range" in {
      (1 to sampleCount).foreach { _ =>
        val v = Faker.number.short(0, 1000).sample()
        v should (be >= 0.toShort and be <= 1000.toShort)
      }
    }

    "generate chars within range" in {
      (1 to sampleCount).foreach { _ =>
        val v = Faker.number.char('A', 'Z').sample()
        v should (be >= 'A' and be <= 'Z')
      }
    }

    "generate bigDecimal within range" in {
      (1 to sampleCount).foreach { _ =>
        val v = Faker.number.bigDecimal(BigDecimal(0), BigDecimal(100), 3).sample()
        v should (be >= BigDecimal(0) and be <= BigDecimal(100))
        v.scale shouldBe 3
      }
    }

    "generate BigInt beyond Long range" in {
      val min = BigInt(Long.MaxValue) + 1
      val max = min + 100
      (1 to sampleCount).foreach { _ =>
        val v = Faker.number.bigInt(min, max).sample()
        v should (be >= min and be <= max)
      }
    }

    "generate positive and negative ints" in {
      Faker.number.positiveInt.sample() should be > 0
      Faker.number.negativeInt.sample() should be < 0
    }

    "generate positive and negative longs" in {
      (1 to sampleCount).foreach { _ =>
        Faker.number.positiveLong.sample() should be > 0L
        Faker.number.negativeLong.sample() should be < 0L
      }
    }

    "handle min == max for double" in {
      Faker.number.double(3.14, 3.14).sample() shouldBe 3.14
    }

    "generate percentage 0-100" in {
      (1 to sampleCount).foreach { _ =>
        val v = Faker.number.percentage.sample()
        v should (be >= 0 and be <= 100)
      }
    }
  }

  "Faker.string" should {
    "generate alphabetic strings of exact length" in {
      forAll(Gen.choose(1, 50)) { len =>
        val s = Faker.string.alphabetic(len).sample()
        s should have length len
        s should fullyMatch regex s"[a-zA-Z]{$len}"
      }
    }

    "generate alphanumeric strings" in {
      forAll(Gen.choose(1, 50)) { len =>
        val s = Faker.string.alphanumeric(len).sample()
        s should have length len
      }
    }

    "generate numeric strings" in {
      forAll(Gen.choose(1, 20)) { len =>
        val s = Faker.string.numeric(len).sample()
        s should have length len
        s should fullyMatch regex s"\\d{$len}"
      }
    }

    "generate hex strings" in {
      val s = Faker.string.hex(12).sample()
      s should have length 12
      s should fullyMatch regex "[a-fA-F0-9]{12}"
    }

    "generate cyrillic strings" in {
      // Content + length pinned (was length-only, asserting nothing about the script — #211).
      val cyrillicPattern = "[Ѐ-ӿ]{10}"
      val s               = Faker.string.cyrillic(10).sample()
      s should fullyMatch regex cyrillicPattern
      "abcdefghij" shouldNot fullyMatch regex cyrillicPattern // pattern rejects Latin (negative)
    }

    "generate strings from custom alphabet" in {
      val s = Faker.string.fromAlphabet("abc", 20).sample()
      s should have length 20
      s.toSet.subsetOf(Set('a', 'b', 'c')) shouldBe true
    }

    "generate strings with length between min and max" in {
      forAll(Gen.choose(1, 10), Gen.choose(1, 20)) { (min, extra) =>
        val max = min + extra
        val s   = Faker.string.lengthBetween(min, max, "abcdef").sample()
        s.length should (be >= min and be <= max)
      }
    }

    "reject null and empty regex patterns" in {
      assertThrows[IllegalArgumentException](Faker.string.matching(null))
      assertThrows[IllegalArgumentException](Faker.string.matching(""))
    }
  }

  "Faker.uuid" should {
    "generate valid UUID strings" in {
      forAll(Gen.const(())) { _ =>
        Faker.uuid.string.sample() should fullyMatch regex "[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}"
      }
    }

    "generate distinct UUIDs" in {
      val uuids = (1 to sampleCount).map(_ => Faker.uuid.string.sample())
      uuids.distinct.size shouldBe sampleCount
    }
  }

  "Faker.person" should {
    "generate only valid gender values" in {
      // Deterministic regression guard: every draw stays within the sealed Gender domain
      // (catches a new variant that gender() forgets to wire in). Full distribution
      // coverage would need a seedable generator.
      val validGenders = Set(Gender.Male, Gender.Female, Gender.Unspecified)
      val genders      = (1 to sampleCount).map(_ => Faker.person.gender().sample())
      genders.size shouldBe sampleCount
      genders.foreach(g => validGenders should contain(g))
    }

    "generate non-empty first names" in {
      Faker.person.firstName().sample() should not be empty
    }

    "generate gendered first names" in {
      val maleName = Faker.person.firstName(Gender.Male).sample()
      FakerData.maleFirstNames should contain(maleName)

      val femaleName = Faker.person.firstName(Gender.Female).sample()
      FakerData.femaleFirstNames should contain(femaleName)
    }

    "generate non-empty last names" in {
      FakerData.lastNames should contain(Faker.person.lastName().sample())
    }

    "generate full names with space" in {
      val name = Faker.person.fullName().sample()
      name should include(" ")
    }

    "generate job titles from catalog" in {
      FakerData.jobTitles should contain(Faker.person.jobTitle().sample())
    }

    "generate prefixes from catalog" in {
      FakerData.personPrefixes should contain(Faker.person.prefix().sample())
    }

    "generate dot-separated lowercase company email names" in {
      (1 to sampleCount).foreach { _ =>
        Faker.person.companyEmailName().sample() should fullyMatch regex "[a-z0-9]+(\\.[a-z0-9]+)*"
      }
    }
  }

  "Faker.internet" should {
    "generate emails with default domain" in {
      Faker.internet.email().sample() should endWith("@example.com")
    }

    "generate emails with custom domain" in {
      forAll(Gen.identifier.suchThat(_.nonEmpty)) { domain =>
        Faker.internet.email(s"$domain.com").sample() should endWith(s"@$domain.com")
      }
    }

    "generate emails from name" in {
      val email = Faker.internet.email("John Smith", "corp.com").sample()
      email should endWith("@corp.com")
      email should include("john")
    }

    "normalize email local parts identically to the legacy regex chain" in {
      def referenceLocalPart(name: String): String = {
        val lp = name.toLowerCase.replaceAll("[^a-z0-9]+", ".").stripPrefix(".").stripSuffix(".")
        if (lp.isEmpty) "user" else lp
      }
      val domain                                   = "corp.com"
      val fixtures                                 = Seq(
        "John Smith",
        "MiXeD---Case42",
        "--a--",
        "...",
        "!!!",
        "",
        "1234",
        "  spaced  out  ",
        "Áccent Ünál",
        "İstanbul İnal", // dotted İ: String.toLowerCase special casing
        "ж_кириллица-42",
        "🙂x🙂y",        // non-BMP: surrogate pairs must collapse per code unit like the regex did
        "x🙂🙂",         // trailing surrogate run must trim like a trailing dot
      )
      val nameGen                                  = Gen.oneOf(
        Gen.oneOf(fixtures),
        Gen.asciiPrintableStr,
        Gen.listOf(Gen.oneOf(Gen.alphaNumChar, Gen.oneOf(' ', '-', '.', '_', '!', 'É', 'ж', 'İ'))).map(_.mkString),
      )
      forAll(nameGen) { name =>
        val out        = Faker.internet.email(name, domain).sample()
        out should endWith("@" + domain)
        val local      = out.dropRight(domain.length + 1)
        val normalized = local.dropRight(7) // strip "." + 6-char random suffix
        normalized shouldBe referenceLocalPart(name)
      }
      fixtures.foreach { name =>
        val out        = Faker.internet.email(name, domain).sample()
        val normalized = out.dropRight(domain.length + 1).dropRight(7)
        normalized shouldBe referenceLocalPart(name)
      }
    }

    "produce well-formed company email names" in {
      (1 to 1000).foreach { _ =>
        val name = Faker.person.companyEmailName().sample()
        name should fullyMatch regex "[a-z0-9]+(\\.[a-z0-9]+)*"
      }
    }

    "generate usernames" in {
      val username = Faker.internet.username().sample()
      username should not be empty
      username should not contain " "
    }

    "generate URLs with protocol" in {
      Faker.internet.url().sample() should startWith("https://")
      Faker.internet.url("http").sample() should startWith("http://")
    }

    "generate passwords of specified length" in {
      forAll(Gen.choose(8, 64)) { len =>
        Faker.internet.password(len).sample() should have length len
      }
    }

    "generate user agents from catalog" in {
      FakerData.userAgents should contain(Faker.internet.userAgent().sample())
    }

    "generate valid IPv4 addresses" in {
      (1 to sampleCount).foreach { _ =>
        val ip     = Faker.internet.ipv4().sample()
        val octets = ip.split("\\.").map(_.toInt)
        octets should have length 4
        octets(0) should (be >= 1 and be <= 254)
        octets(1) should (be >= 0 and be <= 255)
        octets(2) should (be >= 0 and be <= 255)
        octets(3) should (be >= 1 and be <= 254)
      }
    }

    "generate valid IPv6 addresses" in {
      (1 to 1000).foreach { _ =>
        val ipv6   = Faker.internet.ipv6().sample()
        val groups = ipv6.split(":")
        groups should have length 8
        all(groups.toSeq) should fullyMatch regex "[0-9a-f]{4}"
      }
    }

    "generate domains from catalog" in {
      FakerData.domains should contain(Faker.internet.domain().sample())
    }

    "fall back to the 'user' local part when the name has no alphanumerics" in {
      val email = Faker.internet.email("!!!", "corp.com").sample()
      email should startWith("user.")
      email should endWith("@corp.com")
    }

    "reject empty email domain" in {
      assertThrows[IllegalArgumentException] {
        Faker.internet.email("John Smith", "").sample()
      }
    }
  }

  "Faker.location" should {
    "generate countries" in {
      val country = Faker.location.country().sample()
      country shouldBe a[Country]
    }

    "generate country codes" in {
      val code = Faker.location.countryCode().sample()
      code should have length 2
    }

    "generate cities for country" in {
      val city = Faker.location.city(Country.RU).sample()
      FakerData.citiesByCountry(Country.RU) should contain(city)
    }

    "fallback to US cities for unknown country" in {
      val city = Faker.location.city(Country.custom("XX")).sample()
      FakerData.citiesByCountry(Country.US) should contain(city)
    }

    "generate street addresses" in {
      val addr = Faker.location.streetAddress().sample()
      addr should not be empty
      addr should fullyMatch regex "\\d+ .+"
    }

    "generate postal codes per country" in {
      Faker.location.postalCode(Country.RU).sample() should fullyMatch regex "\\d{6}"
      Faker.location.postalCode(Country.US).sample() should fullyMatch regex "\\d{5}"
      Faker.location.postalCode(Country.BR).sample() should fullyMatch regex "\\d{8}"
      Faker.location.postalCode(Country.AR).sample() should fullyMatch regex "\\d{4}"
      Faker.location.postalCode(Country.JP).sample() should fullyMatch regex "\\d{7}"
      Faker.location.postalCode(Country.AU).sample() should fullyMatch regex "\\d{4}"
      Faker.location.postalCode(Country.MX).sample() should fullyMatch regex "\\d{5}"
      Faker.location.postalCode(Country.DE).sample() should fullyMatch regex "\\d{5}"
      Faker.location.postalCode(Country.CN).sample() should fullyMatch regex "\\d{6}"
      Faker.location.postalCode(Country.IN).sample() should fullyMatch regex "\\d{6}"
      Faker.location.postalCode(Country.CA).sample() should fullyMatch regex "[A-Z0-9]{6}"
      Faker.location.postalCode(Country.custom("ZZ")).sample() should fullyMatch regex "[a-zA-Z0-9]{6}"
    }

    "generate latitude within valid range" in {
      (1 to sampleCount).foreach { _ =>
        val lat = Faker.location.latitude().sample()
        lat should (be >= -90.0 and be < 90.0)
      }
    }

    "generate longitude within valid range" in {
      (1 to sampleCount).foreach { _ =>
        val lon = Faker.location.longitude().sample()
        lon should (be >= -180.0 and be < 180.0)
      }
    }
  }

  "Date generators" should {
    "format generated local dates for Gatling session values" in {
      val date = Faker.date
        .between(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31))
        .format("yyyy-MM-dd")
        .sample()

      date should fullyMatch regex "2026-01-\\d{2}"
    }

    "generate dates between boundaries" in {
      val from = LocalDate.of(2025, 1, 1)
      val to   = LocalDate.of(2025, 12, 31)
      (1 to sampleCount).foreach { _ =>
        val d = Faker.date.between(from, to).sample()
        d.isBefore(from) shouldBe false
        d.isAfter(to) shouldBe false
      }
    }

    "handle same from and to date" in {
      val d = LocalDate.of(2025, 6, 15)
      Faker.date.between(d, d).sample() shouldBe d
    }

    "reject from after to" in {
      assertThrows[IllegalArgumentException] {
        Faker.date.between(LocalDate.of(2026, 1, 1), LocalDate.of(2025, 1, 1))
      }
    }

    "generate past dates within bounds" in {
      forAll(Gen.choose(1L, 365L)) { days =>
        val today = LocalDate.now()
        val d     = Faker.date.past(days, today).sample()
        d.isAfter(today) shouldBe false
        d.isBefore(today.minusDays(days)) shouldBe false
      }
    }

    "generate future dates within bounds" in {
      forAll(Gen.choose(1L, 365L)) { days =>
        val today = LocalDate.now()
        val d     = Faker.date.future(days, today).sample()
        d.isBefore(today) shouldBe false
        d.isAfter(today.plusDays(days)) shouldBe false
      }
    }

    "generate date offset within bounds" in {
      val base = LocalDate.of(2025, 6, 1)
      (1 to sampleCount).foreach { _ =>
        val d = Faker.date.offset(base, -10, 10).sample()
        d.isBefore(base.minusDays(10)) shouldBe false
        d.isAfter(base.plusDays(10)) shouldBe false
      }
    }

    "generate datetime offset within bounds on whole-unit steps" in {
      val base = LocalDateTime.of(2025, 6, 1, 12, 30, 15)
      (1 to sampleCount).foreach { _ =>
        val d = Faker.date.offset(base, 0, 5).sample()
        val k = ChronoUnit.DAYS.between(base, d)
        d shouldBe base.plusDays(k)
        k should (be >= 0L and be <= 5L)
      }
    }

    "generate datetime offset across zero with a non-day unit" in {
      val base    = LocalDateTime.of(2025, 6, 1, 12, 30, 15)
      val samples = (1 to sampleCount * 4).map(_ => Faker.date.offset(base, -10, 10, ChronoUnit.HOURS).sample())
      samples.foreach { d =>
        val k = ChronoUnit.HOURS.between(base, d)
        d shouldBe base.plusHours(k)
        k should (be >= -10L and be <= 10L)
      }
      samples.exists(_.isBefore(base)) shouldBe true
      samples.exists(_.isAfter(base)) shouldBe true
    }

    "generate deterministic datetime offset when bounds are equal" in {
      val base = LocalDateTime.of(2025, 6, 1, 0, 0)
      (1 to sampleCount).foreach { _ =>
        Faker.date.offset(base, 3, 3, ChronoUnit.WEEKS).sample() shouldBe base.plusWeeks(3)
      }
    }

    "produce both inclusive endpoints of a datetime offset range" in {
      val base    = LocalDateTime.of(2025, 6, 1, 0, 0)
      val samples = (1 to sampleCount * 4).map(_ => Faker.date.offset(base, 0, 1).sample()).toSet
      samples should contain(base)
      samples should contain(base.plusDays(1))
    }

    "reject datetime offset with min greater than max" in {
      assertThrows[IllegalArgumentException] {
        Faker.date.offset(LocalDateTime.of(2025, 6, 1, 0, 0), 5, 0)
      }
    }

    "reject datetime offset with unsupported unit" in {
      assertThrows[IllegalArgumentException] {
        Faker.date.offset(LocalDateTime.of(2025, 6, 1, 0, 0), 0, 5, ChronoUnit.FOREVER)
      }
    }

    "format datetime offset output with a pattern" in {
      val base = LocalDateTime.of(2026, 1, 2, 3, 4, 5)
      val s    = Faker.date.formatDateTime(Faker.date.offset(base, 2, 2), "yyyy-MM-dd'T'HH:mm:ss").sample()
      s shouldBe "2026-01-04T03:04:05"
    }

    "reproduce the documented RandomDateFeeder migration mapping" in {
      // docs mapping under test: RandomDateFeeder("createdAt", 30, 0) has an EXCLUSIVE upper
      // delta, so its replacement is offset(base, 0, 29) — base+30 must never appear.
      val base     = LocalDateTime.of(2025, 6, 1, 12, 0, 0)
      val expected = (0 to 29).map(k => base.plusDays(k.toLong).format(DateTimeFormatter.ISO_LOCAL_DATE)).toSet
      val gen      = Faker.date.formatDateTime(Faker.date.offset(base, 0, 29), "yyyy-MM-dd")
      val seen     = (1 to sampleCount * 8).map(_ => gen.sample()).toSet
      seen.subsetOf(expected) shouldBe true
      seen should not contain base.plusDays(30L).format(DateTimeFormatter.ISO_LOCAL_DATE)
    }

    "reproduce the documented zero-delta RandomDateFeeder mapping" in {
      // docs/migration.md edge case: P == 0 && N == 0 is a valid legacy config that always returns
      // the base date; it maps to offset(from, 0, 0), not the general (inverted) offset(from, 0, -1).
      val base = LocalDateTime.of(2025, 6, 1, 12, 0, 0)
      (1 to sampleCount).foreach { _ =>
        Faker.date.offset(base, 0, 0).sample() shouldBe base
      }
    }

    "reproduce the documented timezone-pattern migration recipe" in {
      // docs/migration.md edge case: zone-aware legacy patterns map through atZone(tz) before formatting.
      val base = LocalDateTime.of(2026, 1, 2, 3, 4, 5)
      val s    = Faker.date
        .offset(base, 2, 2)
        .map(_.atZone(ZoneId.of("UTC")).format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")))
        .sample()
      s shouldBe "2026-01-04T03:04:05Z"
    }

    "fail fast when a zone pattern is applied without the atZone recipe" in {
      val gen = Faker.date.formatDateTime(
        Faker.date.offset(LocalDateTime.of(2026, 1, 2, 3, 4, 5), 2, 2),
        "yyyy-MM-dd'T'HH:mm:ssXXX",
      )
      assertThrows[UnsupportedTemporalTypeException] {
        gen.sample()
      }
    }

    "generate date ranges where start <= end" in {
      val from = LocalDate.of(2025, 1, 1)
      val to   = LocalDate.of(2025, 12, 31)
      (1 to sampleCount).foreach { _ =>
        val (start, end) = Faker.date.range(from, to, 1, 30).sample()
        start.isAfter(end) shouldBe false
        start.isBefore(from) shouldBe false
        end.isAfter(to) shouldBe false
      }
    }

    "generate date ranges respecting minimum length" in {
      val from = LocalDate.of(2025, 1, 1)
      val to   = LocalDate.of(2025, 1, 10)
      (1 to sampleCount).foreach { _ =>
        val (start, end) = Faker.date.range(from, to, minLengthDays = 5, maxLengthDays = 7).sample()
        java.time.temporal.ChronoUnit.DAYS.between(start, end) should (be >= 5L and be <= 7L)
      }
    }

    "reject date ranges where minimum length cannot fit" in {
      assertThrows[IllegalArgumentException] {
        Faker.date.range(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 3), minLengthDays = 5)
      }
    }

    "reject date ranges with inverted length bounds" in {
      assertThrows[IllegalArgumentException] {
        Faker.date.range(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31), minLengthDays = 5, maxLengthDays = 3)
      }
    }

    "generate today's date for an explicit zone" in {
      val zone   = ZoneId.of("UTC")
      val before = LocalDate.now(zone)
      val d      = Faker.date.today(zone).sample()
      val after  = LocalDate.now(zone)
      d.isBefore(before) shouldBe false
      d.isAfter(after) shouldBe false
    }

    "generate the current datetime for an explicit zone" in {
      val zone   = ZoneId.of("UTC")
      val before = LocalDateTime.now(zone)
      val d      = Faker.date.now(zone).sample()
      val after  = LocalDateTime.now(zone)
      d.isBefore(before) shouldBe false
      d.isAfter(after) shouldBe false
    }

    "generate datetimes between boundaries" in {
      val from = LocalDateTime.of(2025, 1, 1, 0, 0)
      val to   = LocalDateTime.of(2025, 1, 2, 0, 0)
      (1 to sampleCount).foreach { _ =>
        val d = Faker.date.between(from, to).sample()
        d.isBefore(from) shouldBe false
        d.isAfter(to) shouldBe false
      }
    }

    "handle equal datetime boundaries and reject inverted ones" in {
      val at = LocalDateTime.of(2025, 6, 15, 12, 30)
      Faker.date.between(at, at).sample() shouldBe at
      assertThrows[IllegalArgumentException] {
        Faker.date.between(at.plusSeconds(1), at)
      }
    }

    "format generated local datetimes for Gatling session values" in {
      val at = LocalDateTime.of(2026, 1, 2, 3, 4, 5)
      Faker.date.between(at, at).format("yyyy-MM-dd'T'HH:mm:ss").sample() shouldBe "2026-01-02T03:04:05"
    }
  }

  "Faker.finance" should {
    "generate PAN numbers passing Luhn validation" in {
      (1 to sampleCount).foreach { _ =>
        val pan = Faker.finance.pan().sample()
        withClue(s"PAN $pan failed Luhn: ") {
          LuhnValidator.validate(pan) shouldBe true
        }
      }
    }

    "generate PAN with specified BINs" in {
      (1 to sampleCount).foreach { _ =>
        val pan = Faker.finance.pan("421345", "541673").sample()
        withClue(s"PAN $pan failed Luhn: ") {
          LuhnValidator.validate(pan) shouldBe true
        }
        pan should (startWith("421345") or startWith("541673"))
      }
    }

    "generate amounts within range" in {
      (1 to sampleCount).foreach { _ =>
        val amt = Faker.finance.amount(BigDecimal(10), BigDecimal(100)).sample()
        amt should (be >= BigDecimal(10) and be <= BigDecimal(100))
        amt.scale shouldBe 2
      }
    }

    "generate money with currency" in {
      val m = Faker.finance.money(BigDecimal(1), BigDecimal(10), "EUR").sample()
      m.currency shouldBe "EUR"
      m.amount should (be >= BigDecimal(1) and be <= BigDecimal(10))
    }

    "generate currencies from catalog" in {
      FakerData.currencies should contain(Faker.finance.currency().sample())
    }

    "generate account numbers of specified length" in {
      forAll(Gen.choose(10, 30)) { len =>
        Faker.finance.accountNumber(len).sample() should fullyMatch regex s"\\d{$len}"
      }
    }

    "generate BIC codes" in {
      val bic = Faker.finance.bic().sample()
      bic.length should (be >= 8 and be <= 11)
    }

    "generate IBANs with valid ISO 7064 check digits for multiple countries" in {
      Seq(Country.DE, Country.GB, Country.FR, Country.ES, Country.IT, Country.RU, Country.BR).foreach { c =>
        val iban = Faker.finance.iban(c).sample()
        withClue(s"$c iban $iban: ") {
          iban should startWith(c.iso2)
          // iban4j Iban.valueOf throws InvalidCheckDigitException on a wrong checksum — must not throw.
          noException should be thrownBy org.iban4j.Iban.valueOf(iban)
        }
      }
    }

    "generate transaction IDs with prefix" in {
      Faker.finance.transactionId("pay").sample() should startWith("pay-")
    }
  }

  "Faker.commerce" should {
    "generate product names from catalog" in {
      FakerData.products should contain(Faker.commerce.productName().sample())
    }

    "generate categories from catalog" in {
      FakerData.categories should contain(Faker.commerce.category().sample())
    }

    "generate SKUs with prefix" in {
      Faker.commerce.sku("ITEM").sample() should startWith("ITEM-")
    }

    "generate order IDs" in {
      Faker.commerce.orderId().sample() should startWith("ord-")
    }

    "generate prices in USD within the requested bounds" in {
      (1 to sampleCount).foreach { _ =>
        val price = Faker.commerce.price(BigDecimal(5), BigDecimal(9)).sample()
        price.currency shouldBe "USD"
        price.amount should (be >= BigDecimal(5) and be <= BigDecimal(9))
      }
    }
  }

  "Russian government identifiers" should {
    "generate INN (person) with 12 digits and valid control digits" in {
      (1 to sampleCount).foreach { _ =>
        val inn = Faker.ru.inn.person().sample()
        inn should fullyMatch regex "\\d{12}"
        withClue(s"person INN $inn checksum: ")(org.galaxio.gatling.feeders.GovIdValidators.validNatInn(inn) shouldBe true)
      }
    }

    "generate INN (company) with 10 digits and a valid control digit" in {
      (1 to sampleCount).foreach { _ =>
        val inn = Faker.ru.inn.company().sample()
        inn should fullyMatch regex "\\d{10}"
        withClue(s"company INN $inn checksum: ")(org.galaxio.gatling.feeders.GovIdValidators.validJurInn(inn) shouldBe true)
      }
    }

    "generate INN that passes Hibernate Validator's official @INN constraint" in {
      val validator = InnHolder.validator()
      (1 to sampleCount).foreach { _ =>
        val holder     = new InnHolder(Faker.ru.inn.person().sample(), Faker.ru.inn.company().sample())
        val violations = validator.validate(holder)
        withClue(s"INN ${holder.individual} / ${holder.juridical} rejected by @INN: ")(violations.isEmpty shouldBe true)
      }
    }

    "generate KPP with correct format" in {
      (1 to sampleCount).foreach { _ =>
        Faker.ru.kpp().sample() should fullyMatch regex "\\d{9}"
      }
    }

    "generate OGRN with valid checksum" in {
      (1 to sampleCount).foreach { _ =>
        val ogrn = Faker.ru.ogrn().sample()
        ogrn should have length 13
        withClue(s"OGRN $ogrn checksum: ") {
          ogrn.substring(0, 12).toLong % 11 % 10 shouldBe ogrn.substring(12, 13).toInt
        }
      }
    }

    "generate OGRNIP with valid checksum" in {
      (1 to sampleCount).foreach { _ =>
        val ogrnip = Faker.ru.ogrnip().sample()
        ogrnip should have length 15
        withClue(s"OGRNIP $ogrnip checksum: ") {
          ogrnip.substring(0, 14).toLong % 13 % 10 shouldBe ogrnip.substring(14, 15).toInt
        }
      }
    }

    "generate SNILS with 11 digits and a valid control number" in {
      (1 to sampleCount).foreach { _ =>
        val snils = Faker.ru.snils().sample()
        snils should fullyMatch regex "\\d{11}"
        withClue(s"SNILS $snils checksum: ")(org.galaxio.gatling.feeders.GovIdValidators.validSnils(snils) shouldBe true)
      }
    }

    "generate passport with correct format" in {
      (1 to sampleCount).foreach { _ =>
        Faker.passport.ru().sample() should fullyMatch regex "\\d{10}"
      }
    }
  }

  "Brazilian identifiers" should {
    "generate formatted CPF" in {
      (1 to sampleCount).foreach { _ =>
        Faker.br.cpf(formatted = true).sample() should fullyMatch regex "\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}"
      }
    }

    "generate raw CPF with valid checksum" in {
      (1 to sampleCount).foreach { _ =>
        val cpf = Faker.br.cpf().sample()
        cpf should fullyMatch regex "\\d{11}"
        withClue(s"CPF $cpf checksum: ") {
          validateCpf(cpf) shouldBe true
        }
      }
    }

    "generate formatted CPF with valid checksum and raw CPF without separators" in {
      (1 to 1000).foreach { _ =>
        val formatted = Faker.br.cpf(formatted = true).sample()
        formatted should fullyMatch regex "\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}"
        withClue(s"formatted CPF $formatted checksum: ") {
          validateCpf(formatted.filterNot(c => c == '.' || c == '-')) shouldBe true
        }
        Faker.br.cpf(formatted = false).sample() should not include "."
      }
    }

    "generate CPF base digits uniformly over 0-9 on every position, leading zero included" in {
      val sampleSize = 10000
      Seq(false, true).foreach { formatted =>
        val values = Vector.fill(sampleSize)(Faker.br.cpf(formatted).sample())
        assertUniformBaseDigits(values, baseLength = 9)
        values.foreach(assertValidCpf(_, formatted))
        values.foreach(assertRejectedByOppositeCpfMode(_, formatted))
      }
      Vector.fill(sampleSize)(Faker.br.cpf().sample()).foreach(assertValidCpf(_, formatted = false))
    }

    "generate CPF safely from shared generators used by many threads" in {
      Seq(false, true).foreach { formatted =>
        val values = sampleConcurrently(Faker.br.cpf(formatted))
        values should have size 4000
        values.foreach(assertValidCpf(_, formatted))
        values.exists(_.startsWith("0")) shouldBe true
      }
    }

    "build CPF with exact check digits from given base digits, both formats" in {
      Seq(
        "000000001" -> "00000000191",
        "012345678" -> "01234567890",
        "000000210" -> "00000021008",
        "000000121" -> "00000012106",
        "000000035" -> "00000003530",
        "000000050" -> "00000005070",
      ).foreach { case (base, expected) =>
        val raw       = Faker.br.generateCpf(digitsFrom(base), formatted = false)
        val formatted = Faker.br.generateCpf(digitsFrom(base), formatted = true)
        raw shouldBe expected
        formatted shouldBe s"${expected.slice(0, 3)}.${expected.slice(3, 6)}.${expected.slice(6, 9)}-${expected.slice(9, 11)}"
        assertValidCpf(raw, formatted = false)
        assertValidCpf(formatted, formatted = true)
        assertRejectedByOppositeCpfMode(raw, formatted = false)
        assertRejectedByOppositeCpfMode(formatted, formatted = true)
      }
    }

    "discard a CPF base of one repeated digit and draw the next base" in {
      (0 to 9).foreach { d =>
        val repeated = d.toString * 9
        val result   = Faker.br.generateCpf(digitsFrom(repeated + "000000001"), formatted = false)
        result shouldBe "00000000191"
        assertValidCpf(result, formatted = false)
      }
    }
  }

  "Argentinian identifiers" should {
    "generate DNI values" in {
      (1 to sampleCount).foreach { _ =>
        val dni = Faker.ar.dni().sample()
        dni should fullyMatch regex "\\d{8}"
        dni.toInt should (be >= 10000000 and be <= 99999999)
      }
    }

    "generate formatted DNI" in {
      Faker.ar.dni(formatted = true).sample() should fullyMatch regex "\\d{2}\\.\\d{3}\\.\\d{3}"
    }
  }

  "US identifiers" should {
    "generate SSN with valid format" in {
      (1 to sampleCount).foreach { _ =>
        val ssn  = Faker.us.ssn().sample()
        ssn should fullyMatch regex "\\d{3}-\\d{2}-\\d{4}"
        val area = ssn.take(3).toInt
        area should not be 0
        area should not be 666
        area should be < 900
      }
    }

    "generate raw SSN without dashes" in {
      Faker.us.ssn(formatted = false).sample() should fullyMatch regex "\\d{9}"
    }
  }

  "UK identifiers" should {
    "generate NINO with valid format" in {
      (1 to sampleCount).foreach { _ =>
        val nino   = Faker.gb.nino().sample()
        nino should fullyMatch regex "[A-Z]{2}\\d{6}[A-D]"
        val prefix = nino.take(2)
        Set("BG", "GB", "NK", "KN", "TN", "NT", "ZZ") should not contain prefix
        "DFIQUV".toSet should not contain nino.head
      }
    }
  }

  "French identifiers" should {
    // Independent oracle for the INSEE NIR key. It is anchored on the official documentation
    // sample below, so a transcription mistake here cannot silently agree with a production
    // bug — that anchor is what removes the #211 tautology (test formula == production formula).
    val nirKeyOracle: Long => Int = base => (97L - base % 97L).toInt

    "anchor the NIR key oracle on the official INSEE sample" in {
      nirKeyOracle(2550814168025L) shouldBe 38      // NIR "2 55 08 14 168 025" -> key 38 (INSEE doc example)
      nirKeyOracle(2550814168026L) should not be 38 // corrupted base shifts the key (negative)
    }

    "generate NIR with valid key" in {
      (1 to sampleCount).foreach { _ =>
        val nir = Faker.fr.nir().sample()
        nir should fullyMatch regex "\\d{15}"
        nir.takeRight(2).toInt shouldBe nirKeyOracle(nir.take(13).toLong)
      }
    }
  }

  "Spanish identifiers" should {
    // Independent NIF letter oracle, anchored on officially documented number->letter pairs
    // (tautology guard, #211 — see NIR comment above).
    val nifLetterOracle: Int => Char = digits => "TRWAGMYFPDXBNJZSQVHLCKE".charAt(digits % 23)

    "anchor the NIF letter oracle on officially documented pairs" in {
      nifLetterOracle(0) shouldBe 'T'
      nifLetterOracle(12345678) shouldBe 'Z'      // canonical example DNI 12345678Z
      nifLetterOracle(99999999) shouldBe 'R'      // documented test NIF 99999999R
      nifLetterOracle(12345679) should not be 'Z' // corrupted number shifts the letter (negative)
    }

    "generate NIF with valid check letter" in {
      (1 to sampleCount).foreach { _ =>
        val nif = Faker.es.nif().sample()
        nif should fullyMatch regex "\\d{8}[A-Z]"
        nif.last shouldBe nifLetterOracle(nif.take(8).toInt)
      }
    }
  }

  "Italian identifiers" should {
    "generate Codice Fiscale with correct structure" in {
      (1 to sampleCount).foreach { _ =>
        val cf = Faker.it.codiceFiscale().sample()
        cf should have length 16
        cf should fullyMatch regex "[A-Z]{6}\\d{2}[A-Z]\\d{2}[A-Z]\\d{3}[A-Z]"
      }
    }

    "generate Codice Fiscale with only valid day codes (01-31 or 41-71, never 32-40)" in {
      val dayCodes = (1 to 10000).map(_ => Faker.it.codiceFiscale().sample().substring(9, 11).toInt)
      dayCodes.foreach { d =>
        withClue(s"day code $d must be in 01..31 or 41..71: ") {
          ((d >= 1 && d <= 31) || (d >= 41 && d <= 71)) shouldBe true
        }
      }
      dayCodes.exists(d => d >= 32 && d <= 40) shouldBe false
      dayCodes.exists(_ <= 31) shouldBe true // at least one male code
      dayCodes.exists(_ >= 41) shouldBe true // at least one female code
    }

    "generate Codice Fiscale whose control character passes the it.kamaladafrica validator" in {
      (1 to 1000).foreach { _ =>
        val cf = Faker.it.codiceFiscale().sample()
        withClue(s"$cf must pass codice-fiscale format+control validation: ") {
          _root_.it.kamaladafrica.codicefiscale.CodiceFiscale.isFormatValid(cf) shouldBe true
        }
      }
    }
  }

  "Standard product/book codes" should {
    "generate EAN-13 with a valid check digit" in {
      (1 to sampleCount).foreach { _ =>
        val ean = Faker.finance.ean13().sample()
        ean should fullyMatch regex "\\d{13}"
        org.apache.commons.validator.routines.checkdigit.EAN13CheckDigit.EAN13_CHECK_DIGIT.isValid(ean) shouldBe true
      }
    }

    "generate ISBN-13 with a valid check digit" in {
      (1 to sampleCount).foreach { _ =>
        val isbn = Faker.finance.isbn13().sample()
        isbn should fullyMatch regex "(978|979)\\d{10}"
        org.apache.commons.validator.routines.checkdigit.ISBNCheckDigit.ISBN13_CHECK_DIGIT.isValid(isbn) shouldBe true
      }
    }

    "generate ISBN-10 with a valid check digit" in {
      (1 to sampleCount).foreach { _ =>
        val isbn = Faker.finance.isbn10().sample()
        isbn should fullyMatch regex "\\d{9}[\\dX]"
        org.apache.commons.validator.routines.checkdigit.ISBNCheckDigit.ISBN10_CHECK_DIGIT.isValid(isbn) shouldBe true
      }
    }
  }

  "Device identifiers" should {
    "generate an IMEI with a valid Luhn check digit" in {
      (1 to sampleCount).foreach { _ =>
        val imei = Faker.device.imei().sample()
        imei should fullyMatch regex "\\d{15}"
        org.apache.commons.validator.routines.checkdigit.LuhnCheckDigit.LUHN_CHECK_DIGIT.isValid(imei) shouldBe true
      }
    }
  }

  "Vehicle identifiers" should {
    "generate a VIN that passes vin-utils validation" in {
      (1 to sampleCount).foreach { _ =>
        val vin = Faker.vehicle.vin().sample()
        vin should have length 17
        _root_.de.kyrychenko.utils.vin.VinValidatorUtils.isValidVin(vin) shouldBe true
      }
    }
  }

  "Polish identifiers" should {
    "generate a PESEL that passes viepovsky validation" in {
      (1 to sampleCount).foreach { _ =>
        val pesel = Faker.pl.pesel().sample()
        pesel should fullyMatch regex "\\d{11}"
        withClue(s"$pesel must be a valid PESEL: ") {
          _root_.io.github.viepovsky.polishutils.pesel.PeselValidator.isPeselValid(pesel) shouldBe true
        }
      }
    }
  }

  "Swedish identifiers" should {
    "generate a personnummer that passes dev.personnummer validation" in {
      (1 to sampleCount).foreach { _ =>
        val pnr = Faker.se.personnummer().sample()
        pnr should fullyMatch regex "\\d{10}"
        withClue(s"$pnr must be a valid personnummer: ")(_root_.dev.personnummer.Personnummer.valid(pnr) shouldBe true)
      }
    }
    "never generate löpnummer 000 (reserved, fails validation)" in {
      (1 to sampleCount).foreach { _ =>
        val pnr = Faker.se.personnummer().sample()
        pnr.substring(6, 9) should not be "000"
      }
    }
  }

  "Brazilian companies" should {
    "generate a CNPJ with valid check digits" in {
      val validator = new _root_.br.com.caelum.stella.validation.CNPJValidator()
      (1 to sampleCount).foreach { _ =>
        val cnpj = Faker.br.cnpj().sample()
        withClue(s"CNPJ $cnpj must be valid: ")(noException should be thrownBy validator.assertValid(cnpj))
      }
    }

    "generate a formatted CNPJ" in {
      (1 to sampleCount).foreach { _ =>
        Faker.br.cnpj(formatted = true).sample() should fullyMatch regex "\\w{2}\\.\\w{3}\\.\\w{3}/\\w{4}-\\d{2}"
      }
    }

    "generate CNPJ base digits uniformly over 0-9 on every position, leading zero included" in {
      val sampleSize = 10000
      Seq(false, true).foreach { formatted =>
        val values = Vector.fill(sampleSize)(Faker.br.cnpj(formatted).sample())
        assertUniformBaseDigits(values, baseLength = 12)
        values.foreach(assertValidCnpj(_, formatted))
        values.foreach(assertRejectedByOppositeCnpjMode(_, formatted))
      }
      Vector.fill(sampleSize)(Faker.br.cnpj().sample()).foreach(assertValidCnpj(_, formatted = false))
    }

    "generate CNPJ safely from shared generators used by many threads" in {
      Seq(false, true).foreach { formatted =>
        val values = sampleConcurrently(Faker.br.cnpj(formatted))
        values should have size 4000
        values.foreach(assertValidCnpj(_, formatted))
        values.exists(_.startsWith("0")) shouldBe true
      }
    }

    "build CNPJ with exact check digits from given base digits, both formats" in {
      Seq(
        "000000000001" -> "00000000000191",
        "012345670001" -> "01234567000195",
        "123456780001" -> "12345678000195",
        "000000000210" -> "00000000021008",
        "000000000121" -> "00000000012106",
        "000000000035" -> "00000000003530",
        "000000000050" -> "00000000005070",
      ).foreach { case (base, expected) =>
        val raw       = Faker.br.generateCnpj(digitsFrom(base), formatted = false)
        val formatted = Faker.br.generateCnpj(digitsFrom(base), formatted = true)
        raw shouldBe expected
        formatted shouldBe
          s"${expected.slice(0, 2)}.${expected.slice(2, 5)}.${expected.slice(5, 8)}/${expected.slice(8, 12)}-${expected.slice(12, 14)}"
        assertValidCnpj(raw, formatted = false)
        assertValidCnpj(formatted, formatted = true)
        assertRejectedByOppositeCnpjMode(raw, formatted = false)
        assertRejectedByOppositeCnpjMode(formatted, formatted = true)
      }
    }

    "discard only the all-zero CNPJ base and draw the next base" in {
      val result = Faker.br.generateCnpj(digitsFrom("000000000000" + "000000000001"), formatted = false)
      result shouldBe "00000000000191"
      assertValidCnpj(result, formatted = false)
    }

    "keep a CNPJ base of one repeated non-zero digit, which the validator accepts" in {
      Seq(
        "111111111111" -> "11111111111180",
        "222222222222" -> "22222222222259",
        "333333333333" -> "33333333333328",
        "444444444444" -> "44444444444405",
        "555555555555" -> "55555555555576",
        "666666666666" -> "66666666666645",
        "777777777777" -> "77777777777714",
        "888888888888" -> "88888888888893",
        "999999999999" -> "99999999999962",
      ).foreach { case (base, expected) =>
        val result = Faker.br.generateCnpj(digitsFrom(base), formatted = false)
        result shouldBe expected
        assertValidCnpj(result, formatted = false)
      }
    }
  }

  "Russian vehicle plates" should {
    "generate a гос. номер in the standard format" in {
      (1 to sampleCount).foreach { _ =>
        Faker.ru.licensePlate().sample() should fullyMatch regex "[АВЕКМНОРСТУХ]\\d{3}[АВЕКМНОРСТУХ]{2}\\d{2}"
      }
    }
  }

  "German identifiers" should {
    "generate Steueridentifikationsnummer" in {
      (1 to sampleCount).foreach { _ =>
        val tin = Faker.de.steueridentifikationsnummer().sample()
        tin should fullyMatch regex "[1-9]\\d{10}"
      }
    }

    "generate TIN with non-zero first digit and digits-only body across a large sample" in {
      (1 to 1000).foreach { _ =>
        val tin = Faker.de.steueridentifikationsnummer().sample()
        tin should have length 11
        tin.charAt(0) should not be '0'
        tin should fullyMatch regex "[1-9][0-9]{10}"
      }
    }
  }

  "Passport for various countries" should {
    "generate correct formats" in {
      Faker.passport.number(Country.US).sample() should fullyMatch regex "\\d{9}"
      Faker.passport.number(Country.AR).sample() should fullyMatch regex "[A-Z0-9]{9}"
      Faker.passport.number(Country.BR).sample() should fullyMatch regex "[A-Z0-9]{8}"
      Faker.passport.number(Country.RU).sample() should fullyMatch regex "\\d{10}"
      Faker.passport.number(Country.custom("ZZ")).sample() should fullyMatch regex "[A-Z0-9]{9}"
    }
  }

  "Faker.phone" should {
    "generate Russian mobile phones" in {
      (1 to sampleCount).foreach { _ =>
        Faker.phone.mobile(Country.RU).sample() should startWith("+7")
      }
    }

    "generate US mobile phones" in {
      (1 to sampleCount).foreach { _ =>
        Faker.phone.mobile(Country.US).sample() should startWith("+1")
      }
    }

    "generate phones for all 16 supported countries" in {
      val countries = Seq(
        Country.RU,
        Country.AR,
        Country.BR,
        Country.US,
        Country.GB,
        Country.DE,
        Country.FR,
        Country.ES,
        Country.IT,
        Country.AE,
        Country.JP,
        Country.CN,
        Country.IN,
        Country.CA,
        Country.AU,
        Country.MX,
      )
      countries.foreach { c =>
        noException should be thrownBy Faker.phone.mobile(c).sample()
      }
    }

    "build phones via builder" in {
      val phone = Faker.phone.builder
        .forCountry(Country.RU)
        .withFormat(PhoneFormatMode.E164)
        .build
        .sample()
      phone should startWith("+7")
    }

    "build custom phones with builder" in {
      val phone = Faker.phone.builder
        .withCountryCode("+7")
        .withAreaCodes("999")
        .withLength(10)
        .build
        .sample()
      phone should include("999")
    }

    "fail clearly for unsupported country phone metadata" in {
      val error = intercept[IllegalArgumentException] {
        Faker.phone.mobile(Country.custom("ZZ")).sample()
      }
      error.getMessage should include("No phone formats configured")
    }

    "generate toll-free numbers in the fixed US pattern" in {
      (1 to sampleCount).foreach { _ =>
        Faker.phone.tollFree().sample() should fullyMatch regex "\\((800|833|844|855|866|877|888)\\) \\d{3}-\\d{4}"
      }
    }

    "format mobile numbers in national and international modes" in {
      (1 to sampleCount).foreach { _ =>
        Faker.phone.mobile(Country.RU, PhoneFormatMode.National).sample() should
          fullyMatch regex "\\+7 \\d{3} \\d{3}-\\d{2}-\\d{2}"
        Faker.phone.mobile(Country.RU, PhoneFormatMode.International).sample() should
          fullyMatch regex "\\+7 \\d{3} \\d{3}-\\d{2}-\\d{2}"
      }
    }

    "generate toll-free numbers via the TollFree format mode" in {
      Faker.phone.mobile(Country.US, PhoneFormatMode.TollFree).sample() should
        fullyMatch regex "\\((800|833|844|855|866|877|888)\\) \\d{3}-\\d{4}"
    }

    "generate phones from explicit custom formats" in {
      val format = PhoneFormat("+99", 8, Seq("55"), "+XX XXXX XXXX")
      (1 to sampleCount).foreach { _ =>
        Faker.phone.fromFormats(PhoneFormatMode.E164, format).sample() should fullyMatch regex "\\+99\\d{8}"
      }
    }

    "reject fromFormats without formats" in {
      assertThrows[IllegalArgumentException] {
        Faker.phone.fromFormats(PhoneFormatMode.E164)
      }
    }

    "build default US phones when no country or code is configured" in {
      (1 to sampleCount).foreach { _ =>
        Faker.phone.builder.build.sample() should fullyMatch regex "\\+1(201|212)\\d{7}"
      }
    }

    "apply area code, length, and template overrides to a country preset" in {
      (1 to sampleCount).foreach { _ =>
        val phone = Faker.phone.builder
          .forCountry(Country.RU)
          .withAreaCodes("999")
          .withLength(10)
          .withTemplate("+X (XXX) XXX-XX-XX")
          .withFormat(PhoneFormatMode.National)
          .build
          .sample()
        phone should fullyMatch regex "\\+7 \\(999\\) \\d{3}-\\d{2}-\\d{2}"
      }
    }
  }

  "Faker.weather" should {
    "generate conditions from catalog" in {
      FakerData.weatherConditions should contain(Faker.weather.condition().sample())
    }

    "generate temperature within range" in {
      (1 to sampleCount).foreach { _ =>
        Faker.weather.temperatureCelsius().sample() should (be >= -30.0 and be <= 45.0)
      }
    }

    "generate humidity 0-100" in {
      (1 to sampleCount).foreach { _ =>
        Faker.weather.humidityPercent().sample() should (be >= 0 and be <= 100)
      }
    }

    "generate pressure in realistic range" in {
      (1 to sampleCount).foreach { _ =>
        Faker.weather.pressureHPa().sample() should (be >= 950 and be <= 1050)
      }
    }
  }

  "Faker.lorem" should {
    "generate words from catalog" in {
      FakerData.loremWords should contain(Faker.lorem.word().sample())
    }

    "generate word sequences of exact count" in {
      forAll(Gen.choose(1, 20)) { n =>
        Faker.lorem.words(n).sample().split(" ") should have length n
      }
    }

    "generate sentences with capitalization and period" in {
      val sentence = Faker.lorem.sentence(4).sample()
      sentence.head.isUpper shouldBe true
      sentence should endWith(".")
    }

    "reject zero word count" in {
      assertThrows[IllegalArgumentException] {
        Faker.lorem.words(0)
      }
    }

    "generate a single catalog word with no separator for words(1)" in {
      (1 to 1000).foreach { _ =>
        val one = Faker.lorem.words(1).sample()
        one should not include " "
        FakerData.loremWords should contain(one)
      }
    }

    "join exactly N catalog words with single spaces" in {
      forAll(Gen.choose(2, 30)) { n =>
        val text  = Faker.lorem.words(n).sample()
        val words = text.split(" ", -1)
        words should have length n
        all(words.toSeq) should not be empty
        words.foreach(w => FakerData.loremWords should contain(w))
        text.count(_ == ' ') shouldBe n - 1
      }
    }
  }

  "Faker.localization" should {
    "map countries to currencies" in {
      Faker.localization.currency(Country.RU).sample() shouldBe "RUB"
      Faker.localization.currency(Country.US).sample() shouldBe "USD"
      Faker.localization.currency(Country.DE).sample() shouldBe "EUR"
      Faker.localization.currency(Country.GB).sample() shouldBe "GBP"
      Faker.localization.currency(Country.JP).sample() shouldBe "JPY"
      Faker.localization.currency(Country.CN).sample() shouldBe "CNY"
      Faker.localization.currency(Country.IN).sample() shouldBe "INR"
      Faker.localization.currency(Country.CA).sample() shouldBe "CAD"
      Faker.localization.currency(Country.AU).sample() shouldBe "AUD"
      Faker.localization.currency(Country.MX).sample() shouldBe "MXN"
      Faker.localization.currency(Country.AR).sample() shouldBe "ARS"
      Faker.localization.currency(Country.BR).sample() shouldBe "BRL"
      Faker.localization.currency(Country.AE).sample() shouldBe "AED"
      Faker.localization.currency(Country.custom("ZZ")).sample() shouldBe "USD"
    }

    "map countries to language codes" in {
      Faker.localization.languageCode(Country.RU).sample() shouldBe "ru"
      Faker.localization.languageCode(Country.BR).sample() shouldBe "pt"
      Faker.localization.languageCode(Country.FR).sample() shouldBe "fr"
      Faker.localization.languageCode(Country.JP).sample() shouldBe "ja"
      Faker.localization.languageCode(Country.CN).sample() shouldBe "zh"
      Faker.localization.languageCode(Country.AR).sample() shouldBe "es"
      Faker.localization.languageCode(Country.DE).sample() shouldBe "de"
      Faker.localization.languageCode(Country.ES).sample() shouldBe "es"
      Faker.localization.languageCode(Country.IT).sample() shouldBe "it"
      Faker.localization.languageCode(Country.IN).sample() shouldBe "hi"
      Faker.localization.languageCode(Country.MX).sample() shouldBe "es"
      Faker.localization.languageCode(Country.US).sample() shouldBe "en"
      Faker.localization.languageCode(Country.custom("ZZ")).sample() shouldBe "en"
    }

    "pick localization countries from the built-in catalog" in {
      Faker.localization.country().sample() shouldBe a[Country]
    }
  }

  "Faker.oneOf" should {
    "pick from sequence" in {
      val items  = Vector("a", "b", "c")
      val picked = (1 to 100).map(_ => Faker.oneOf(items).sample()).toSet
      picked.subsetOf(items.toSet) shouldBe true
      picked.size should be > 1
    }

    "pick from varargs" in {
      val picked = Faker.oneOf("x", "y", "z").sample()
      Set("x", "y", "z") should contain(picked)
    }

    "reject empty sequence" in {
      assertThrows[IllegalArgumentException] {
        Faker.oneOf(Vector.empty[String])
      }
    }
  }

  "Generator combinators" should {
    "sequence collects results" in {
      val gens   = Seq(Generator.const(1), Generator.const(2), Generator.const(3))
      val result = Generator.sequence(gens).sample()
      result shouldBe Vector(1, 2, 3)
    }

    "listOf generates n values" in {
      forAll(Gen.choose(0, 50)) { n =>
        val result = Generator.listOf(n, Faker.number.int(1, 10)).sample()
        result should have size n
        all(result) should (be >= 1 and be <= 10)
      }
    }

    "mapOf generates key-value pairs" in {
      val result = Generator
        .mapOf(
          (Generator.const("a"), Faker.number.int(1, 10)),
          (Generator.const("b"), Faker.number.int(1, 10)),
        )
        .sample()
      result should contain key "a"
      result should contain key "b"
    }

    "tupleOf combines generators" in {
      val (a, b) = Generator.tupleOf(Generator.const(1), Generator.const("x")).sample()
      a shouldBe 1
      b shouldBe "x"
    }

    "tupleOf3 combines three generators" in {
      val (a, b, c) = Generator.tupleOf(Generator.const(1), Generator.const("x"), Generator.const(true)).sample()
      a shouldBe 1
      b shouldBe "x"
      c shouldBe true
    }
  }

  "Model classes" should {
    "reject empty field name" in {
      assertThrows[IllegalArgumentException] {
        Field("", Generator.const("x"))
      }
    }

    "reject empty currency in Money" in {
      assertThrows[IllegalArgumentException] {
        Money(BigDecimal(1), "")
      }
    }

    "reject empty iso2 in custom Country" in {
      assertThrows[IllegalArgumentException] {
        Country.custom("")
      }
    }

    "provide Java-friendly BigDecimal in Money" in {
      val m = Money(BigDecimal("19.99"), "USD")
      m.javaAmount shouldBe new java.math.BigDecimal("19.99")
    }

    "uppercase iso2 and keep the explicit display name in custom Country" in {
      val named = Country.custom("zz", "Zetland")
      named.iso2 shouldBe "ZZ"
      named.displayName shouldBe "Zetland"

      Country.custom("yy").displayName shouldBe "YY"
    }
  }

  "toFeeder syntax on Generator" should {
    "create single-field feeder" in {
      val feeder = Faker.number.int(1, 10).toFeeder("num")
      val record = feeder.next()
      record should contain key "num"
    }
  }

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

  private def assertValidCpf(value: String, formatted: Boolean): Unit = {
    withClue(s"CPF $value (formatted=$formatted): ")(noException should be thrownBy new StellaCpf(formatted).assertValid(value))
    if (formatted) value should fullyMatch regex "\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}"
    else value should fullyMatch regex "\\d{11}"
  }

  private def assertRejectedByOppositeCpfMode(value: String, formatted: Boolean): Unit =
    withClue(s"CPF $value (formatted=$formatted) must fail the opposite validator: ") {
      an[Exception] should be thrownBy new StellaCpf(!formatted).assertValid(value)
    }

  private def assertValidCnpj(value: String, formatted: Boolean): Unit = {
    withClue(s"CNPJ $value (formatted=$formatted): ")(
      noException should be thrownBy new StellaCnpj(formatted).assertValid(value),
    )
    if (formatted) value should fullyMatch regex "\\d{2}\\.\\d{3}\\.\\d{3}/\\d{4}-\\d{2}"
    else value should fullyMatch regex "\\d{14}"
  }

  private def assertRejectedByOppositeCnpjMode(value: String, formatted: Boolean): Unit =
    withClue(s"CNPJ $value (formatted=$formatted) must fail the opposite validator: ") {
      an[Exception] should be thrownBy new StellaCnpj(!formatted).assertValid(value)
    }

  // Every digit 0..9 must take ~1/10 of every base position: leading zero and zeros anywhere are part of the range.
  private def assertUniformBaseDigits(values: Seq[String], baseLength: Int): Unit = {
    val bases = values.map(_.filter(_.isDigit).take(baseLength))
    (0 until baseLength).foreach { position =>
      val counts = bases.groupBy(_.charAt(position)).view.mapValues(_.size).toMap
      ('0' to '9').foreach { digit =>
        val share = counts.getOrElse(digit, 0).toDouble / bases.size
        withClue(s"share of '$digit' at base position $position: ")((share >= 0.08 && share <= 0.12) shouldBe true)
      }
    }
  }

  // A deterministic digit source: the given digits in order.
  private def digitsFrom(digits: String): () => Int = {
    val it = digits.iterator.map(_.asDigit)
    () => it.next()
  }

  // 8 threads x 500 samples of one shared generator, started together from a barrier.
  private def sampleConcurrently(gen: Generator[String], threads: Int = 8, perThread: Int = 500): Vector[String] = {
    implicit val pool: ExecutionContextExecutorService =
      ExecutionContext.fromExecutorService(Executors.newFixedThreadPool(threads))
    val ready                                          = new CountDownLatch(threads)
    val started                                        = new CountDownLatch(1)
    try {
      val batches = Vector.fill(threads) {
        Future {
          ready.countDown()
          started.await()
          Vector.fill(perThread)(gen.sample())
        }
      }
      ready.await(30, TimeUnit.SECONDS) shouldBe true
      started.countDown()
      Await.result(Future.sequence(batches), 60.seconds).flatten
    } finally pool.shutdownNow()
  }

  private def validateCpf(cpf: String): Boolean = {
    val digits                 = cpf.map(_.asDigit)
    def check(count: Int): Int = {
      val sum = digits.take(count).zip((count + 1) to 2 by -1).map { case (d, w) => d * w }.sum
      val mod = (sum * 10) % 11
      if (mod == 10) 0 else mod
    }
    digits(9) == check(9) && digits(10) == check(10)
  }
}
