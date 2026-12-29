package org.galaxio.gatling.feeders.faker

import _root_.de.kyrychenko.utils.vin.VinValidatorUtils
import _root_.io.github.viepovsky.polishutils.pesel.PeselGenerator
import _root_.it.kamaladafrica.codicefiscale.city.{CityProvider => CfCityProvider}
// National-ID generation libraries — aliased with `_root_.` to avoid clashing with the `it`/`br`/`pl` Faker
// objects and the `it.*`/`br.*` package roots.
import _root_.it.kamaladafrica.codicefiscale.{City => CfCity, CodiceFiscale, Person => CfPerson}
import com.mifmif.common.regex.Generex
import org.apache.commons.validator.routines.checkdigit.{EAN13CheckDigit, ISBNCheckDigit, LuhnCheckDigit}
import org.galaxio.gatling.utils.phone.{PhoneFormat, TypePhone}
import org.galaxio.gatling.utils.{RandomDataGenerators, RandomPhoneGenerator}

import java.time.format.DateTimeFormatter
import java.time.temporal.{ChronoUnit, TemporalUnit}
import java.time.{LocalDate, LocalDateTime, ZoneId}
import java.util.UUID
import java.util.concurrent.ThreadLocalRandom
import scala.annotation.tailrec
import scala.jdk.CollectionConverters._
import scala.math.BigDecimal.RoundingMode

/** Faker facade for generating load-test data.
  *
  * The API is intentionally domain-oriented: use `Faker.internet.email()` or `Faker.ru.inn.person()` in scenarios, then pass
  * generators into `GeneratedFeeder` when Gatling needs session records.
  */
object Faker {

  /** UUID generators. */
  object uuid {
    def value: Generator[UUID]    = Generator.delay(UUID.randomUUID())
    def string: Generator[String] = value.map(_.toString)
  }

  /** Primitive and JVM-friendly number generators. */
  object number {
    def int(min: Int, max: Int): Generator[Int] = {
      require(min <= max, s"min must be <= max: $min > $max")
      Generator.delay(if (min == max) min else ThreadLocalRandom.current().nextLong(min.toLong, max.toLong + 1L).toInt)
    }

    def long(min: Long, max: Long): Generator[Long] = {
      require(min <= max, s"min must be <= max: $min > $max")
      Generator.delay(nextLongInclusive(min, max))
    }

    /** Generates a double in [min, max). Note: max is exclusive per JDK ThreadLocalRandom contract. */
    def double(min: Double, max: Double): Generator[Double] = {
      require(min <= max, s"min must be <= max: $min > $max")
      Generator.delay(if (min == max) min else ThreadLocalRandom.current().nextDouble(min, max))
    }

    def float(min: Float, max: Float): Generator[Float] =
      double(min.toDouble, max.toDouble).map(_.toFloat)

    def byte(min: Byte = Byte.MinValue, max: Byte = Byte.MaxValue): Generator[Byte] =
      int(min.toInt, max.toInt).map(_.toByte)

    def short(min: Short = Short.MinValue, max: Short = Short.MaxValue): Generator[Short] =
      int(min.toInt, max.toInt).map(_.toShort)

    def char(min: Char = 'A', max: Char = 'z'): Generator[Char] =
      int(min.toInt, max.toInt).map(_.toChar)

    def bigInt(min: BigInt, max: BigInt): Generator[BigInt] = {
      require(min <= max, s"min must be <= max: $min > $max")
      val range = max - min + 1
      Generator.delay(min + randomBigInt(range))
    }

    def bigDecimal(min: BigDecimal, max: BigDecimal, scale: Int = 2): Generator[BigDecimal] = {
      require(scale >= 0, s"scale must be >= 0: $scale")
      require(min <= max, s"min must be <= max: $min > $max")
      val factor   = BigDecimal(10).pow(scale)
      val minUnits = (min.setScale(scale, RoundingMode.CEILING) * factor).toBigInt
      val maxUnits = (max.setScale(scale, RoundingMode.FLOOR) * factor).toBigInt
      require(minUnits <= maxUnits, s"range has no values at scale $scale: $min..$max")
      bigInt(minUnits, maxUnits).map(units => (BigDecimal(units) / factor).setScale(scale))
    }

    def boolean: Generator[Boolean] =
      Generator.delay(ThreadLocalRandom.current().nextBoolean())

    def positiveInt: Generator[Int]   = int(1, Int.MaxValue)
    def positiveLong: Generator[Long] = long(1L, Long.MaxValue)
    def negativeInt: Generator[Int]   = int(Int.MinValue, -1)
    def negativeLong: Generator[Long] = long(Long.MinValue, -1L)
    def percentage: Generator[Int]    = int(0, 100)

    private def nextLongInclusive(min: Long, max: Long): Long =
      if (min == max) min
      else if (min == Long.MinValue && max == Long.MaxValue) ThreadLocalRandom.current().nextLong()
      else {
        // span wraps negative iff the mathematical distance max - min >= 2^63; the narrow predicate
        // below is equivalent to BigInt(max) - BigInt(min) + 1 <= Long.MaxValue on every input pair
        // (boundary: distance exactly Long.MaxValue stays wide), so span + 1 never overflows.
        val span = max - min
        if (span >= 0 && span < Long.MaxValue) min + ThreadLocalRandom.current().nextLong(span + 1L)
        else {
          @tailrec
          def retry(): Long = {
            val value = ThreadLocalRandom.current().nextLong()
            if (value >= min && value <= max) value else retry()
          }
          retry()
        }
      }

    private def randomBigInt(exclusiveUpperBound: BigInt): BigInt = {
      require(exclusiveUpperBound > 0, s"exclusiveUpperBound must be > 0: $exclusiveUpperBound")
      val bytes = new Array[Byte]((exclusiveUpperBound.bitLength + 7) / 8)

      @tailrec
      def retry(): BigInt = {
        ThreadLocalRandom.current().nextBytes(bytes)
        val candidate = BigInt(1, bytes)
        if (candidate < exclusiveUpperBound) candidate else retry()
      }

      retry()
    }
  }

  /** String generators for identifiers, payload fields, and templates. */
  object string {
    def alphabetic(length: Int): Generator[String] =
      Generator.delay(RandomDataGenerators.lettersString(length))

    def alphanumeric(length: Int): Generator[String] =
      Generator.delay(RandomDataGenerators.alphanumericString(length))

    def numeric(length: Int): Generator[String] =
      Generator.delay(RandomDataGenerators.digitString(length))

    def hex(length: Int): Generator[String] =
      Generator.delay(RandomDataGenerators.hexString(length))

    def cyrillic(length: Int): Generator[String] =
      Generator.delay(RandomDataGenerators.cyrillicString(length))

    def fromAlphabet(alphabet: String, length: Int): Generator[String] =
      Generator.delay(RandomDataGenerators.stringFromAlphabet(alphabet, length))

    def lengthBetween(min: Int, max: Int, alphabet: String): Generator[String] =
      number.int(min, max).flatMap(fromAlphabet(alphabet, _))

    /** Generates strings matching a finite regex pattern.
      *
      * This is the generator-based replacement for the legacy `RegexFeeder`. Keep the returned generator in a `val` and reuse
      * it; each generator holds a thread-local automaton instance.
      *
      * The pattern must be compatible with `Generex`/dk.brics.automaton syntax. Lookarounds, backreferences, and other
      * unsupported regex features are rejected.
      */
    def matching(pattern: String): Generator[String] =
      RegexSampler.generator(pattern)
  }

  private object RegexSampler {
    def generator(pattern: String): Generator[String] = {
      val normalizedPattern =
        Option(pattern).getOrElse(throw new IllegalArgumentException("Regex pattern must be non-null"))
      require(normalizedPattern.nonEmpty, "Regex pattern must be non-empty")
      require(Generex.isValidPattern(normalizedPattern), s"Invalid regex pattern: $normalizedPattern")

      val perThread = ThreadLocal.withInitial(() => new Generex(normalizedPattern))
      Generator.delay(perThread.get().random())
    }
  }

  /** Person data generators. */
  object person {
    def gender(): Generator[Gender] =
      oneOf(Gender.Male, Gender.Female, Gender.Unspecified)

    def firstName(gender: Gender = Gender.Unspecified): Generator[String] = gender match {
      case Gender.Male        => oneOf(FakerData.maleFirstNames)
      case Gender.Female      => oneOf(FakerData.femaleFirstNames)
      case Gender.Unspecified => oneOf(FakerData.maleFirstNames ++ FakerData.femaleFirstNames)
    }

    def lastName(): Generator[String] =
      oneOf(FakerData.lastNames)

    def prefix(): Generator[String] =
      oneOf(FakerData.personPrefixes)

    def fullName(gender: Gender = Gender.Unspecified): Generator[String] =
      for {
        first <- firstName(gender)
        last  <- lastName()
      } yield s"$first $last"

    def jobTitle(): Generator[String] =
      oneOf(FakerData.jobTitles)

    def companyEmailName(): Generator[String] =
      fullName().map(normalizeEmailLocalPart)
  }

  /** Lowercases the name, collapses every run of non-`[a-z0-9]` chars to a single dot, and trims leading/trailing dots.
    * Single-pass equivalent of `toLowerCase.replaceAll("[^a-z0-9]+", ".").stripPrefix(".").stripSuffix(".")` — the initial
    * `toLowerCase` stays because its locale-aware special casing (e.g. U+0130) is not reproducible per char.
    */
  private def normalizeEmailLocalPart(name: String): String = {
    val lowered    = name.toLowerCase
    val sb         = new java.lang.StringBuilder(lowered.length)
    // Justification: JMH hot path — lifted @tailrec blocks StringBuilder escape analysis (+24 B/op).
    var pendingDot = false // scalafix:ok DisableSyntax.var
    // Justification: JMH hot path — lifted @tailrec blocks StringBuilder escape analysis (+24 B/op).
    var i          = 0     // scalafix:ok DisableSyntax.var
    // Justification: JMH hot path — lifted @tailrec blocks StringBuilder escape analysis (+24 B/op).
    while (i < lowered.length) { // scalafix:ok DisableSyntax.while
      val c = lowered.charAt(i)
      if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
        if (pendingDot && sb.length > 0) sb.append('.')
        pendingDot = false
        sb.append(c)
      } else {
        pendingDot = true
      }
      i += 1
    }
    sb.toString
  }

  /** Internet-oriented generators. */
  object internet {
    def domain(): Generator[String] =
      oneOf(FakerData.domains)

    def email(domain: String = "example.com"): Generator[String] =
      for {
        name   <- person.fullName()
        suffix <- string.alphanumeric(6)
      } yield emailFromName(name, domain, suffix)

    def email(name: String, domain: String): Generator[String] =
      string.alphanumeric(6).map(emailFromName(name, domain, _))

    def username(): Generator[String] =
      person.fullName().map(_.toLowerCase.replace(' ', '.'))

    def url(protocol: String = "https"): Generator[String] =
      for {
        host <- domain()
        path <- string.alphanumeric(12)
      } yield s"$protocol://$host/$path"

    def password(length: Int = 16): Generator[String] =
      string.fromAlphabet("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!@#$%^&*", length)

    def userAgent(): Generator[String] =
      oneOf(FakerData.userAgents)

    def ipv4(): Generator[String] =
      (number.int(1, 254), number.int(0, 255), number.int(0, 255), number.int(1, 254)).mapN { (a, b, c, d) =>
        s"$a.$b.$c.$d"
      }

    private val Ipv6HexDigits = "0123456789abcdef"

    def ipv6(): Generator[String] =
      Generator.delay {
        val rnd                            = ThreadLocalRandom.current()
        val sb                             = new java.lang.StringBuilder(39)
        @tailrec
        def appendDigits(i: Int): Unit     =
          if (i < 4) {
            sb.append(Ipv6HexDigits.charAt(rnd.nextInt(16)))
            appendDigits(i + 1)
          }
        @tailrec
        def appendGroups(group: Int): Unit =
          if (group < 8) {
            if (group > 0) sb.append(':')
            appendDigits(0)
            appendGroups(group + 1)
          }
        appendGroups(0)
        sb.toString
      }

    private def emailFromName(name: String, domain: String, suffix: String): String = {
      require(domain.nonEmpty, "Email domain must be non-empty")
      val localPart           = normalizeEmailLocalPart(name)
      val normalizedLocalPart = if (localPart.isEmpty) "user" else localPart
      s"$normalizedLocalPart.$suffix@$domain"
    }
  }

  /** Location and address generators for common payload fields. */
  object location {
    def country(): Generator[Country] =
      oneOf(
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

    def countryCode(): Generator[String] =
      country().map(_.iso2)

    def city(country: Country = Country.US): Generator[String] =
      oneOf(FakerData.citiesByCountry.getOrElse(country, FakerData.citiesByCountry(Country.US)))

    def streetName(): Generator[String] =
      oneOf(FakerData.streetNames)

    def streetAddress(country: Country = Country.US): Generator[String] =
      for {
        number <- number.int(1, 9999)
        street <- streetName()
      } yield s"$number $street"

    def postalCode(country: Country = Country.US): Generator[String] = country match {
      case Country.RU => string.numeric(6)
      case Country.AR => string.numeric(4)
      case Country.BR => string.numeric(8)
      case Country.US => string.numeric(5)
      case Country.DE => string.numeric(5)
      case Country.JP => string.numeric(7)
      case Country.CN => string.numeric(6)
      case Country.IN => string.numeric(6)
      case Country.CA => string.alphanumeric(6).map(_.toUpperCase)
      case Country.AU => string.numeric(4)
      case Country.MX => string.numeric(5)
      case _          => string.alphanumeric(6)
    }

    def latitude(): Generator[Double] =
      number.double(-90.0, 90.0)

    def longitude(): Generator[Double] =
      number.double(-180.0, 180.0)
  }

  /** Localization helpers for locale-sensitive test data choices. */
  object localization {
    def country(): Generator[Country] =
      location.country()

    def currency(country: Country): Generator[String] = country match {
      case Country.RU                                        => Generator.const("RUB")
      case Country.AR                                        => Generator.const("ARS")
      case Country.BR                                        => Generator.const("BRL")
      case Country.GB                                        => Generator.const("GBP")
      case Country.AE                                        => Generator.const("AED")
      case Country.JP                                        => Generator.const("JPY")
      case Country.CN                                        => Generator.const("CNY")
      case Country.IN                                        => Generator.const("INR")
      case Country.CA                                        => Generator.const("CAD")
      case Country.AU                                        => Generator.const("AUD")
      case Country.MX                                        => Generator.const("MXN")
      case Country.DE | Country.FR | Country.ES | Country.IT => Generator.const("EUR")
      case _                                                 => Generator.const("USD")
    }

    def languageCode(country: Country): Generator[String] = country match {
      case Country.RU => Generator.const("ru")
      case Country.AR => Generator.const("es")
      case Country.BR => Generator.const("pt")
      case Country.DE => Generator.const("de")
      case Country.FR => Generator.const("fr")
      case Country.ES => Generator.const("es")
      case Country.IT => Generator.const("it")
      case Country.JP => Generator.const("ja")
      case Country.CN => Generator.const("zh")
      case Country.IN => Generator.const("hi")
      case Country.MX => Generator.const("es")
      case _          => Generator.const("en")
    }
  }

  /** Date and time generators. */
  object date {
    def today(zone: ZoneId = ZoneId.systemDefault()): Generator[LocalDate] =
      Generator.delay(LocalDate.now(zone))

    def now(zone: ZoneId = ZoneId.systemDefault()): Generator[LocalDateTime] =
      Generator.delay(LocalDateTime.now(zone))

    def between(from: LocalDate, to: LocalDate): Generator[LocalDate] = {
      require(!from.isAfter(to), s"from must be <= to: $from > $to")
      val days = ChronoUnit.DAYS.between(from, to)
      number.long(0L, days).map(from.plusDays)
    }

    def between(from: LocalDateTime, to: LocalDateTime): Generator[LocalDateTime] = {
      require(!from.isAfter(to), s"from must be <= to: $from > $to")
      val seconds = ChronoUnit.SECONDS.between(from, to)
      number.long(0L, seconds).map(from.plusSeconds)
    }

    def past(days: Long, from: LocalDate = LocalDate.now()): Generator[LocalDate] = {
      require(days >= 0, s"days must be >= 0: $days")
      between(from.minusDays(days), from)
    }

    def future(days: Long, from: LocalDate = LocalDate.now()): Generator[LocalDate] = {
      require(days >= 0, s"days must be >= 0: $days")
      between(from, from.plusDays(days))
    }

    def offset(from: LocalDate, minDays: Long, maxDays: Long): Generator[LocalDate] = {
      require(minDays <= maxDays, s"minDays must be <= maxDays: $minDays > $maxDays")
      number.long(minDays, maxDays).map(from.plusDays)
    }

    def offset(
        from: LocalDateTime,
        minOffset: Long,
        maxOffset: Long,
        unit: TemporalUnit = ChronoUnit.DAYS,
    ): Generator[LocalDateTime] = {
      require(minOffset <= maxOffset, s"minOffset must be <= maxOffset: $minOffset > $maxOffset")
      require(from.isSupported(unit), s"unit must be supported by LocalDateTime: $unit")
      number.long(minOffset, maxOffset).map(from.plus(_, unit))
    }

    def range(
        from: LocalDate,
        to: LocalDate,
        minLengthDays: Long = 0L,
        maxLengthDays: Long = 30L,
    ): Generator[(LocalDate, LocalDate)] = {
      require(minLengthDays >= 0, s"minLengthDays must be >= 0: $minLengthDays")
      require(minLengthDays <= maxLengthDays, "minLengthDays must be <= maxLengthDays")
      require(!from.isAfter(to), s"from must be <= to: $from > $to")
      val totalDays   = ChronoUnit.DAYS.between(from, to)
      require(
        minLengthDays <= totalDays,
        s"minLengthDays must fit inside the date range: $minLengthDays > $totalDays",
      )
      val latestStart = to.minusDays(minLengthDays)
      for {
        start       <- between(from, latestStart)
        maxEndLength = math.min(maxLengthDays, ChronoUnit.DAYS.between(start, to))
        length      <- number.long(minLengthDays, maxEndLength)
      } yield {
        start -> start.plusDays(length)
      }
    }

    def formatDate(localDate: Generator[LocalDate], pattern: String): Generator[String] = {
      val formatter = DateTimeFormatter.ofPattern(pattern)
      localDate.map(_.format(formatter))
    }

    def formatDateTime(localDateTime: Generator[LocalDateTime], pattern: String): Generator[String] = {
      val formatter = DateTimeFormatter.ofPattern(pattern)
      localDateTime.map(_.format(formatter))
    }
  }

  /** Finance and commerce-friendly generators. */
  object finance {
    def pan(bins: String*): Generator[String] =
      Generator.delay(GovIdGenerators.pan(bins: _*))

    def amount(min: BigDecimal, max: BigDecimal, scale: Int = 2): Generator[BigDecimal] = {
      require(min <= max, s"min must be <= max: $min > $max")
      number.bigDecimal(min, max, scale)
    }

    def money(min: BigDecimal, max: BigDecimal, currency: String = "USD"): Generator[Money] =
      amount(min, max).map(Money(_, currency))

    def currency(): Generator[String] =
      oneOf(FakerData.currencies)

    def accountNumber(length: Int = 20): Generator[String] =
      string.numeric(length)

    def bic(): Generator[String] =
      for {
        bank         <- string.alphabetic(4).map(_.toUpperCase)
        country      <- location.countryCode()
        locationCode <- string.alphanumeric(2).map(_.toUpperCase)
        branch       <- string.alphanumeric(3).map(_.toUpperCase)
      } yield s"$bank$country$locationCode$branch"

    /** Generates a valid IBAN with correct ISO 7064 Mod 97-10 check digits via iban4j for IBAN-system countries. For countries
      * outside the IBAN system (e.g. US, AR), emits a structural placeholder of the form `&lt;ISO2&gt;00&lt;digits&gt;`.
      */
    def iban(country: Country = Country.DE): Generator[String] =
      for {
        fallbackBody <- string.numeric(20)
      } yield {
        val generated =
          for {
            code <- scala.util.Try(org.iban4j.CountryCode.valueOf(country.iso2))
            iban <- scala.util.Try(org.iban4j.Iban.random(code).toString)
          } yield iban
        generated.getOrElse(s"${country.iso2}00$fallbackBody")
      }

    /** EAN-13 barcode (12 digits + ISO check digit, computed via Apache Commons Validator). */
    def ean13(): Generator[String] =
      for {
        body <- string.numeric(12)
      } yield body + EAN13CheckDigit.EAN13_CHECK_DIGIT.calculate(body)

    /** ISBN-13 book number (`978`/`979` prefix + 9 digits + check digit). */
    def isbn13(): Generator[String] =
      for {
        prefix <- oneOf("978", "979")
        body   <- string.numeric(9)
      } yield {
        val first12 = s"$prefix$body"
        first12 + ISBNCheckDigit.ISBN13_CHECK_DIGIT.calculate(first12)
      }

    /** ISBN-10 book number (9 digits + mod-11 check digit, which may be `X`). */
    def isbn10(): Generator[String] =
      for {
        body <- string.numeric(9)
      } yield body + ISBNCheckDigit.ISBN10_CHECK_DIGIT.calculate(body)

    def transactionId(prefix: String = "txn"): Generator[String] =
      string.alphanumeric(18).map(value => s"$prefix-$value")
  }

  /** Commerce generators for request bodies and order scenarios. */
  object commerce {
    def productName(): Generator[String]                                                             = oneOf(FakerData.products)
    def category(): Generator[String]                                                                = oneOf(FakerData.categories)
    def sku(prefix: String = "SKU"): Generator[String]                                               =
      string.alphanumeric(10).map(value => s"$prefix-$value")
    def orderId(prefix: String = "ord"): Generator[String]                                           =
      string.alphanumeric(16).map(value => s"$prefix-$value")
    def price(min: BigDecimal = BigDecimal(1), max: BigDecimal = BigDecimal(1000)): Generator[Money] =
      finance.money(min, max, "USD")
  }

  /** Phone generators with configurable formatting for all supported countries.
    *
    * Supports 16 countries out of the box. Custom formats can be provided via `fromFormats` or `builder`.
    */
  object phone {
    def mobile(country: Country, format: PhoneFormatMode = PhoneFormatMode.E164): Generator[String] =
      Generator.delay(RandomPhoneGenerator.randomPhone(countryFormats(country), toLegacyPhoneType(format)))

    def tollFree(country: Country = Country.US): Generator[String] =
      Generator.delay(RandomPhoneGenerator.randomPhone(countryFormats(country), TypePhone.TollFreePhoneNumber))

    def fromFormats(format: PhoneFormatMode, formats: PhoneFormat*): Generator[String] = {
      require(formats.nonEmpty, "At least one phone format must be provided")
      Generator.delay(RandomPhoneGenerator.randomPhone(formats, toLegacyPhoneType(format)))
    }

    /** Fluent builder for custom phone number configuration. */
    def builder: PhoneBuilder = PhoneBuilder()

    private def toLegacyPhoneType(format: PhoneFormatMode): TypePhone.TypePhone = format match {
      case PhoneFormatMode.E164          => TypePhone.E164PhoneNumber
      case PhoneFormatMode.National      => TypePhone.PhoneNumber
      case PhoneFormatMode.International => TypePhone.PhoneNumber
      case PhoneFormatMode.TollFree      => TypePhone.TollFreePhoneNumber
    }

    private[faker] def countryFormats(country: Country): Seq[PhoneFormat] = {
      val formats = FakerData.phoneFormatsByCountry.getOrElse(country, Seq.empty)
      require(formats.nonEmpty, s"No phone formats configured for country ${country.iso2}")
      formats
    }
  }

  /** Passport generators. */
  object passport {
    def ru(): Generator[String] =
      Generator.delay(GovIdGenerators.rusPassport())

    def number(country: Country): Generator[String] = country match {
      case Country.RU => ru()
      case Country.AR => string.alphanumeric(9).map(_.toUpperCase)
      case Country.BR => string.alphanumeric(8).map(_.toUpperCase)
      case Country.US => string.numeric(9)
      case _          => string.alphanumeric(9).map(_.toUpperCase)
    }
  }

  /** Russian government and finance identifiers. */
  object ru {
    object inn {
      def person(): Generator[String]  = Generator.delay(GovIdGenerators.natITN())
      def company(): Generator[String] = Generator.delay(GovIdGenerators.jurITN())
    }

    def kpp(): Generator[String]    = Generator.delay(GovIdGenerators.kpp())
    def ogrn(): Generator[String]   = Generator.delay(GovIdGenerators.ogrn())
    def ogrnip(): Generator[String] = Generator.delay(GovIdGenerators.ogrnip())
    def snils(): Generator[String]  = Generator.delay(GovIdGenerators.snils())

    // The 12 Cyrillic letters allowed on Russian plates (those with a Latin look-alike).
    private val plateLetters: Vector[String] = Vector("А", "В", "Е", "К", "М", "Н", "О", "Р", "С", "Т", "У", "Х")

    /** Russian vehicle registration plate (гос. номер), e.g. `А123ВС77` — letter, 3 digits, 2 letters, region. */
    def licensePlate(): Generator[String] =
      for {
        l1     <- oneOf(plateLetters)
        digits <- number.int(0, 999)
        l2     <- oneOf(plateLetters)
        l3     <- oneOf(plateLetters)
        region <- number.int(1, 99)
      } yield f"$l1$digits%03d$l2$l3$region%02d"
  }

  /** Polish identifiers. */
  object pl {

    /** Polish PESEL generated by the `io.github.viepovsky:pesel` library (valid date encoding + check digit). */
    def pesel(): Generator[String] = Generator.delay(PeselGenerator.generatePeselStatic())
  }

  /** Swedish identifiers. */
  object se {

    /** Swedish personnummer `YYMMDDNNNC` (10 digits). The check digit `C` is a Luhn digit over the first 9 (computed via Apache
      * Commons Validator); the result passes `dev.personnummer` validation.
      */
    def personnummer(): Generator[String] =
      for {
        yy     <- number.int(0, 99)
        mm     <- number.int(1, 12)
        dd     <- number.int(1, 28)
        serial <- number.int(1, 999) // löpnummer 001–999; 000 is reserved and fails validation
      } yield {
        val first9 = f"$yy%02d$mm%02d$dd%02d$serial%03d"
        first9 + LuhnCheckDigit.LUHN_CHECK_DIGIT.calculate(first9)
      }
  }

  /** Vehicle identifiers. */
  object vehicle {
    private val vinAlphabet = "ABCDEFGHJKLMNPRSTUVWXYZ0123456789" // excludes I, O, Q per ISO 3779

    /** Vehicle Identification Number (17 chars). The body is random over the legal VIN alphabet; the position-9 check digit is
      * computed by the `vin-utils` library so the value passes VIN validation.
      */
    def vin(): Generator[String] =
      for {
        body <- string.fromAlphabet(vinAlphabet, 17)
      } yield body.updated(8, VinValidatorUtils.getVinCheckSumChar(body))
  }

  /** Device identifiers. */
  object device {

    /** IMEI (15 digits): 14 random digits + a Luhn check digit computed via Apache Commons Validator. */
    def imei(): Generator[String] =
      for {
        body <- string.numeric(14)
      } yield body + LuhnCheckDigit.LUHN_CHECK_DIGIT.calculate(body)
  }

  /** Brazilian identifiers. */
  object br {
    private val CpfSeparators: Map[Int, Char]  = Map(3 -> '.', 6 -> '.', 9 -> '-')
    private val CnpjSeparators: Map[Int, Char] = Map(2 -> '.', 5 -> '.', 8 -> '/', 12 -> '-')

    private val nextRandomDigit: () => Int = () => ThreadLocalRandom.current().nextInt(10)

    // Draws `length` base digits, each uniform over 0..9; a base for which `rejected` holds is drawn again.
    @tailrec
    private def drawBase(nextDigit: () => Int, length: Int, rejected: IndexedSeq[Int] => Boolean): IndexedSeq[Int] = {
      val base = Vector.fill(length)(nextDigit())
      if (rejected(base)) drawBase(nextDigit, length, rejected) else base
    }

    // A CPF made of one repeated digit is refused by the validators, and every CPF base of one repeated digit
    // gives such a number.
    private def repeatedDigit(base: IndexedSeq[Int]): Boolean = base.forall(_ == base.head)

    // A CNPJ is refused only when all its 14 digits are the same, which only the all-zero base gives.
    private def allZero(base: IndexedSeq[Int]): Boolean = base.forall(_ == 0)

    /** The mod-11 check digit of `digits` as the Receita Federal defines it for CPF and CNPJ: from the right, the weights run
      * 2, 3, ... up to `maxWeight` and start over at 2; the digit is 0 when the remainder of the weighted sum is below 2,
      * otherwise 11 minus the remainder.
      */
    private def checkDigit(digits: IndexedSeq[Int], maxWeight: Int): Int = {
      val weightedSum = digits.reverseIterator.zipWithIndex.map { case (digit, index) =>
        digit * (2 + index % (maxWeight - 1))
      }.sum
      val remainder   = weightedSum % 11
      if (remainder < 2) 0 else 11 - remainder
    }

    private def withCheckDigits(base: IndexedSeq[Int], maxWeight: Int): IndexedSeq[Int] = {
      val withFirst = base :+ checkDigit(base, maxWeight)
      withFirst :+ checkDigit(withFirst, maxWeight)
    }

    // CPF weights run from 2 to 11 and CNPJ weights from 2 to 9.
    private val CpfMaxWeight  = 11
    private val CnpjMaxWeight = 9

    // Writes the digits, preceded by the separator of their index when `separators` is given.
    private def render(digits: IndexedSeq[Int], separators: Option[Map[Int, Char]]): String = {
      val out = new StringBuilder(digits.length + separators.fold(0)(_.size))
      digits.zipWithIndex.foreach { case (digit, index) =>
        separators.flatMap(_.get(index)).foreach(separator => out.append(separator))
        out.append(digit)
      }
      out.toString
    }

    private[faker] def generateCpf(nextDigit: () => Int, formatted: Boolean): String =
      render(withCheckDigits(drawBase(nextDigit, 9, repeatedDigit), CpfMaxWeight), Option.when(formatted)(CpfSeparators))

    /** Brazilian CPF (individual): 9 base digits, each uniform over 0..9 (a leading zero included, never nine identical
      * digits), then 2 mod-11 check digits. Formatted as `DDD.DDD.DDD-DD`, otherwise 11 digits.
      */
    def cpf(formatted: Boolean = false): Generator[String] =
      Generator.delay(generateCpf(nextRandomDigit, formatted))

    private[faker] def generateCnpj(nextDigit: () => Int, formatted: Boolean): String =
      render(withCheckDigits(drawBase(nextDigit, 12, allZero), CnpjMaxWeight), Option.when(formatted)(CnpjSeparators))

    /** Brazilian CNPJ (company): 12 decimal base digits, each uniform over 0..9 (a leading zero included, never all zeros),
      * then 2 mod-11 check digits. Formatted as `DD.DDD.DDD/DDDD-DD`, otherwise 14 digits.
      */
    def cnpj(formatted: Boolean = false): Generator[String] =
      Generator.delay(generateCnpj(nextRandomDigit, formatted))
  }

  /** Argentinian identifiers. */
  object ar {
    def dni(formatted: Boolean = false): Generator[String] =
      number.int(10_000_000, 99_999_999).map { value =>
        val raw = value.toString
        if (formatted) raw.replaceFirst("(\\d{2})(\\d{3})(\\d{3})", "$1.$2.$3") else raw
      }
  }

  /** Spanish identifiers. */
  object es {

    /** Generates a NIF (Número de Identificación Fiscal) with a valid check letter.
      *
      * Format: 8 digits + 1 letter. The letter is computed as `digits % 23` mapped to the standard NIF letter table.
      */
    def nif(): Generator[String] =
      Generator.delay {
        val digits  = ThreadLocalRandom.current().nextInt(10000000, 100000000)
        val letters = "TRWAGMYFPDXBNJZSQVHLCKE"
        f"$digits%08d${letters.charAt(digits % 23)}"
      }
  }

  /** Italian identifiers. */
  object it {

    private lazy val cities: Vector[CfCity] = {
      val v = CfCityProvider.ofDefault().findAll().asScala.filter(_.getBelfiore.matches("[A-Z][0-9]{3}")).toVector
      require(v.nonEmpty, "codice-fiscale city registry is empty — check library version")
      v
    }

    /** Generates a valid Italian Codice Fiscale via the `it.kamaladafrica` library: a random fake person (name, surname, birth
      * date, sex) born in a random real comune. The 16-character result has a correctly computed control character and a valid
      * day encoding (01..31 male, 41..71 female), so it passes codice-fiscale validation. The personal data is random — the
      * code is not tied to a real person.
      */
    def codiceFiscale(): Generator[String] =
      for {
        firstname <- string.alphabetic(6).map(_.toUpperCase)
        lastname  <- string.alphabetic(6).map(_.toUpperCase)
        year      <- number.int(1950, 2005)
        month     <- number.int(1, 12)
        day       <- number.int(1, 28)
        female    <- number.int(0, 1)
        cityIndex <- number.int(0, cities.size - 1)
      } yield CodiceFiscale
        .of(
          CfPerson
            .builder()
            .firstname(firstname)
            .lastname(lastname)
            .birthDate(LocalDate.of(year, month, day))
            .isFemale(female == 1)
            .city(cities(cityIndex))
            .build(),
        )
        .getValue
  }

  /** German identifiers. */
  object de {

    /** Generates a Steuerliche Identifikationsnummer (11 digits). Uses a simplified generation that produces structurally
      * valid-looking values — real TIN validation is more complex and not needed for load tests.
      */
    def steueridentifikationsnummer(): Generator[String] =
      Generator.delay {
        val rnd                = ThreadLocalRandom.current()
        val sb                 = new java.lang.StringBuilder(11)
        sb.append(('0' + rnd.nextInt(1, 10)).toChar)
        @tailrec
        def loop(i: Int): Unit =
          if (i < 10) {
            sb.append(('0' + rnd.nextInt(0, 10)).toChar)
            loop(i + 1)
          }
        loop(0)
        sb.toString
      }
  }

  /** United States identifiers. */
  object us {

    /** Generates a Social Security Number (SSN) in format XXX-XX-XXXX. Area numbers 000, 666, and 900-999 are excluded. */
    def ssn(formatted: Boolean = true): Generator[String] =
      Generator.delay {
        val rnd             = ThreadLocalRandom.current()
        @tailrec
        def nextArea(): Int = {
          val candidate = rnd.nextInt(1, 900)
          if (candidate == 666) nextArea() else candidate
        }
        val area            = nextArea()
        val group           = rnd.nextInt(1, 100)
        val serial          = rnd.nextInt(1, 10000)
        if (formatted) f"$area%03d-$group%02d-$serial%04d" else f"$area%03d$group%02d$serial%04d"
      }
  }

  /** United Kingdom identifiers. */
  object gb {

    private val DisallowedPrefixes: Set[String] = Set("BG", "GB", "NK", "KN", "TN", "NT", "ZZ")
    private val FirstLetters: IndexedSeq[Char]  = ('A' to 'Z').filterNot(ch => "DFIQUV".contains(ch))
    private val SecondLetters: IndexedSeq[Char] = ('A' to 'Z').filterNot(ch => "DFIQUVO".contains(ch))

    @tailrec
    private def nextPrefix(rnd: ThreadLocalRandom): String = {
      val first     = FirstLetters(rnd.nextInt(FirstLetters.size))
      val second    = SecondLetters(rnd.nextInt(SecondLetters.size))
      val candidate = s"$first$second"
      if (DisallowedPrefixes.contains(candidate)) nextPrefix(rnd) else candidate
    }

    /** Generates a National Insurance Number (NINO) in format AB123456C.
      *
      * Excludes disallowed prefix combinations (BG, GB, NK, KN, TN, NT, ZZ) and invalid first letters (D, F, I, Q, U, V).
      */
    def nino(): Generator[String] =
      Generator.delay {
        val rnd    = ThreadLocalRandom.current()
        val prefix = nextPrefix(rnd)
        val digits = (1 to 6).map(_ => rnd.nextInt(10)).mkString
        val suffix = ('A' to 'D')(rnd.nextInt(4))
        s"$prefix$digits$suffix"
      }
  }

  /** French identifiers. */
  object fr {

    /** Generates a NIR (Numéro d'Inscription au Répertoire) — French social security number.
      *
      * Format: 1 digit sex + 2 digit year + 2 digit month + 5 digit department/commune + 3 digit order + 2 digit key. Key is
      * computed as 97 - (first 13 digits mod 97).
      */
    def nir(): Generator[String] =
      Generator.delay {
        val sex        = ThreadLocalRandom.current().nextInt(1, 3)
        val year       = ThreadLocalRandom.current().nextInt(0, 100)
        val month      = ThreadLocalRandom.current().nextInt(1, 13)
        val department = ThreadLocalRandom.current().nextInt(1, 96)
        val commune    = ThreadLocalRandom.current().nextInt(1, 1000)
        val order      = ThreadLocalRandom.current().nextInt(1, 1000)
        val base       = f"$sex%01d$year%02d$month%02d$department%02d$commune%03d$order%03d"
        val key        = 97 - (base.toLong % 97)
        f"$base$key%02d"
      }
  }

  /** Weather values for synthetic telemetry and environment-like payloads. */
  object weather {
    def condition(): Generator[String] =
      oneOf(FakerData.weatherConditions)

    def temperatureCelsius(min: Double = -30.0, max: Double = 45.0): Generator[Double] =
      number.double(min, max).map(value => BigDecimal(value).setScale(1, RoundingMode.HALF_UP).toDouble)

    def humidityPercent(): Generator[Int] =
      number.int(0, 100)

    def pressureHPa(): Generator[Int] =
      number.int(950, 1050)
  }

  /** Lorem ipsum generators for payload text. */
  object lorem {
    def word(): Generator[String] =
      oneOf(FakerData.loremWords)

    def words(count: Int): Generator[String] = {
      require(count > 0, s"count must be > 0: $count")
      val data = FakerData.loremWords
      Generator.delay {
        val rnd = ThreadLocalRandom.current()
        val sb  = new java.lang.StringBuilder(count * 8)
        // Justification: JMH hot path — lifted @tailrec blocks StringBuilder escape analysis (+24 B/op, +7% latency).
        var i   = 0 // scalafix:ok DisableSyntax.var
        // Justification: JMH hot path — lifted @tailrec blocks StringBuilder escape analysis (+24 B/op, +7% latency).
        while (i < count) { // scalafix:ok DisableSyntax.while
          if (i > 0) sb.append(' ')
          sb.append(data(rnd.nextInt(data.size)))
          i += 1
        }
        sb.toString
      }
    }

    def sentence(wordsCount: Int = 8): Generator[String] =
      words(wordsCount).map(text => text.capitalize + ".")
  }

  /** Picks one item from a non-empty sequence. */
  def oneOf[A](items: Seq[A]): Generator[A] = {
    require(items.nonEmpty, "oneOf requires at least one item")
    Generator.delay(items(ThreadLocalRandom.current().nextInt(items.size)))
  }

  /** Picks one item from a non-empty varargs list. */
  def oneOf[A](first: A, second: A, rest: A*): Generator[A] =
    oneOf(first +: second +: rest)

  implicit final class GeneratorTuple4Ops[A, B, C, D](
      private val tuple: (Generator[A], Generator[B], Generator[C], Generator[D]),
  ) extends AnyVal {
    def mapN[E](f: (A, B, C, D) => E): Generator[E] =
      for {
        a <- tuple._1
        b <- tuple._2
        c <- tuple._3
        d <- tuple._4
      } yield f(a, b, c, d)
  }
}
