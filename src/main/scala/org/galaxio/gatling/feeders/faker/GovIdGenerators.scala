package org.galaxio.gatling.feeders.faker

import org.galaxio.gatling.utils.RandomDataGenerators.{digitString, lettersString, nextValue}
import org.galaxio.gatling.utils._

import scala.annotation.tailrec

/** Hand-rolled government / financial identifier generators with valid control digits (Russian INN, OGRN, OGRNIP, SNILS, KPP,
  * passport, and the Luhn-checked credit-card PAN).
  *
  * This is the internal source of truth behind the `Faker` DSL (`Faker.ru.*`, `Faker.finance.pan`, `Faker.rusPassport`). The
  * deprecated per-ID feeders and `RandomDataGenerators.random*` methods delegate here too. Not part of the public API.
  */
private[gatling] object GovIdGenerators {

  // Check-digit weight tables (FTS algorithm) — read-only, shared across virtual users, allocated once.
  private val NatInnFactors1: Array[Int] = Array(7, 2, 4, 10, 3, 5, 9, 4, 6, 8)
  private val NatInnFactors2: Array[Int] = Array(3, 7, 2, 4, 10, 3, 5, 9, 4, 6, 8)
  private val JurInnFactors: Array[Int]  = Array(2, 4, 10, 3, 5, 9, 4, 6, 8)

  /** Left-pad a non-negative int with zeros to `width` (cheap replacement for `String.format("%0Nd")`). */
  private def zeroPad(value: Int, width: Int): String = {
    val s = value.toString
    if (s.length >= width) s else "0" * (width - s.length) + s
  }

  private def digitsToString(digits: Array[Int]): String = {
    val sb                 = new java.lang.StringBuilder(digits.length)
    @tailrec
    def loop(i: Int): Unit =
      if (i < digits.length) {
        sb.append(('0' + digits(i)).toChar)
        loop(i + 1)
      }
    loop(0)
    sb.toString
  }

  private def randomDigits(size: Int, fillCount: Int): Array[Int] = {
    val digits             = new Array[Int](size)
    @tailrec
    def loop(i: Int): Unit =
      if (i < fillCount) {
        digits(i) = nextValue(0, 10)
        loop(i + 1)
      }
    loop(0)
    digits
  }

  private def weightedSum(digits: Array[Int], factors: Array[Int], count: Int): Int = {
    @tailrec
    def loop(i: Int, acc: Int): Int =
      if (i < count) loop(i + 1, acc + digits(i) * factors(i)) else acc
    loop(0, 0)
  }

  private def getRandomElement(items: List[Int], intLength: Int): Int = items match {
    case Nil => nextValue(intLength)
    case _   => items(nextValue(items.length))
  }

  private def getRandomElement(items: List[String], stringLength: Int): String = items match {
    case Nil => lettersString(stringLength)
    case _   => items(nextValue(items.length))
  }

  def pan(bins: String*): String = {
    val idNum: String = digitString(9)
    val body: String  = bins.toList match {
      case Nil => s"${digitString(6)}$idNum"
      case bs  => s"${getRandomElement(bs, 6)}$idNum"
    }

    @tailrec
    def luhnSum(i: Int, acc: Int): Int =
      if (i < body.length) {
        val d     = body.charAt(i).asDigit
        val delta =
          if (i % 2 == 0) {
            val doubled = d * 2
            if (doubled > 9) doubled - 9 else doubled
          } else d
        luhnSum(i + 1, acc + delta)
      } else acc

    val controlNum = (10 - luhnSum(0, 0) % 10) % 10
    s"$body$controlNum"
  }

  def ogrn(): String = {
    val indicatorOGRN: Int   = getRandomElement(List(1, 5), 1)
    val year: String         = zeroPad(nextValue(2, 21), 2)
    val ruSubjectNum: String = zeroPad(nextValue(1, 90), 2)
    val idNum: String        = digitString(7)
    val result: String       = s"$indicatorOGRN$year$ruSubjectNum$idNum"
    val rem: Long            = result.toLong % 11

    if (rem == 10) s"${result}0" else s"$result$rem"
  }

  def ogrnip(): String = {
    val indicatorPSRNSP: Int = 3
    val year: String         = zeroPad(nextValue(2, 21), 2)
    val ruSubjectNum: String = zeroPad(nextValue(1, 90), 2)
    val idNum: String        = digitString(9)
    val result: String       = s"$indicatorPSRNSP$year$ruSubjectNum$idNum"
    // (first 14 digits mod 13) mod 10 — always 0..9, so no mod-11-style "== 10" special case is needed.
    val rem: Long            = result.toLong % 13 % 10

    s"$result$rem"
  }

  def kpp(): String = {
    val revenueServiceCode: String = zeroPad(nextValue(1, 10000), 4)
    val reasonForReg: String       = zeroPad(nextValue(1, 100), 2)
    val idNum: String              = zeroPad(nextValue(1, 1000), 3)

    s"$revenueServiceCode$reasonForReg$idNum"
  }

  /** Natural-person ITN (ИНН физлица) = 12 digits with TWO control digits. */
  def natITN(): String = {
    val d = randomDigits(12, 10)
    d(10) = weightedSum(d, NatInnFactors1, 10) % 11 % 10
    d(11) = weightedSum(d, NatInnFactors2, 11) % 11 % 10
    digitsToString(d)
  }

  /** Legal-entity ITN (ИНН юрлица) = 10 digits with ONE control digit. */
  def jurITN(): String = {
    val d = randomDigits(10, 9)
    d(9) = weightedSum(d, JurInnFactors, 9) % 11 % 10
    digitsToString(d)
  }

  def snils(): String = {
    val d                               = randomDigits(9, 9)
    @tailrec
    def snilsSum(i: Int, acc: Int): Int =
      if (i < 9) snilsSum(i + 1, acc + d(i) * (9 - i)) else acc
    val control                         = snilsSum(0, 0) % 101 match {
      case 100 => 0
      case c   => c
    }
    s"${digitsToString(d)}${zeroPad(control, 2)}"
  }

  def rusPassport(): String = {
    val ruSubjectNum: String = zeroPad(nextValue(1, 90), 2)
    val year: String         = zeroPad(nextValue(0, 21), 2)
    val idNum: String        = digitString(6)

    s"$ruSubjectNum$year$idNum"
  }
}
