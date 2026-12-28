package org.galaxio.gatling.assertions.opennfr

import io.circe.Json
import io.gatling.commons.stats.assertion.Assertion
import io.gatling.core.Predef._
import io.gatling.core.assertion.{AssertionPathParts, AssertionWithPath, AssertionWithPathAndTarget}
import io.gatling.core.config.GatlingConfiguration

/** Renders one OpenNFR predicate into one Gatling assertion, or says why it cannot.
  *
  * The rules are `specs/013-opennfr-assertions/contracts/reach.md`, which transcribes upstream's `README.md` § "What any tool
  * can actually run" — the tables' only home. This file implements that transcription and derives nothing of its own: where the
  * two disagree, the table is right and the disagreement is a finding to report upstream (FR-018).
  *
  * Every refusal carries the words of the row that refused it, so a message points back at the rule (FR-009).
  */
private[opennfr] object Reach {

  private val Hierarchy       = "loadtest.group.name"
  private val Request         = "loadtest.request.name"
  private val RequestDuration = "loadtest.request.duration"
  private val GroupDuration   = "loadtest.group.cumulated_duration"

  /** What this library documented for a group up to 1.31.0. Upstream `v0.18.0` gave the name to the wall-clock time of a
    * traversal, which the assertion DSL cannot read: see [[localDecisions]].
    */
  private val WallClockGroupDuration = "loadtest.group.duration"
  private val GroupMetrics           = Set(GroupDuration, WallClockGroupDuration)

  /** Retired at upstream `v0.8.0` — NOT aliased. It named the vantage, the protocol and the granularity in one string when a
    * load generator fixes only the first, and it is published by producers this format is not, so one string could carry two
    * measurements. Kept only so the refusal can name it and point at its replacement.
    */
  private val RetiredDuration = "http.client.request.duration"
  private val Star            = "*"

  /** The response-time statistic `loadtest.request.duration` resolves to. */
  private val ResponseTime = "responseTime"

  /** The statistic `loadtest.group.cumulated_duration` resolves to: the SUM of the durations of the operations the group
    * encloses, not the elapsed time of the traversal, so a run that pauses inside a group is not charged for the pause. Gatling
    * computes the wall-clock quantity too, but it is absent from the interface assertions read, so no configuration makes it
    * assertable.
    */
  private val GroupCumulatedResponseTime = "groupCumulatedResponseTime"

  /** The one numerator that has a Gatling correspondence: `failedRequests` counts KO and nothing else. */
  private val KoFraction: Map[String, Json] = Map("error.type" -> Json.fromString(Star))

  /** One place where this library departs from a published rule (FR-011), recorded with the upstream release it departs from
    * rather than silently taken.
    *
    * @param what
    *   the shape affected
    * @param upstream
    *   where the published rule is recorded upstream
    * @param why
    *   why the departure is taken and what ends it
    */
  final case class LocalDecision(what: String, upstream: String, why: String)

  val localDecisions: List[LocalDecision] = List(
    LocalDecision(
      what = "`loadtest.group.duration` as the cumulated time",
      upstream = "opennfr v0.18.0",
      why = "Upstream gives the name to the wall-clock time of a group and refuses it for Gatling. Documents written for " +
        "picatinny 1.31.0 use it for the cumulated time, so 1.x keeps rendering them with a warning and 2.0.0 refuses it.",
    ),
  )

  /** The warning a predicate that resolves is still owed, if any. */
  def deprecation(p: Predicate): Option[String] =
    Option.when(p.metric.contains(WallClockGroupDuration))(
      s"metric `$WallClockGroupDuration` is the wall-clock time of a group since OpenNFR v0.18.0, which Gatling cannot assert. " +
        s"It is checked against the cumulated time of the group's requests, as before: write `$GroupDuration`. " +
        "picatinny 2.0.0 refuses this spelling.",
    )

  private val Percentile = """^p(\d{1,2}(?:\.\d+)?)$""".r

  // Units are per statistic, not a shared pool: a unit valid for one is not thereby valid for another.
  private val Time   = Map(
    "ns"  -> BigDecimal("0.000001"),
    "us"  -> BigDecimal("0.001"),
    "ms"  -> BigDecimal(1),
    "s"   -> BigDecimal(1000),
    "min" -> BigDecimal(60000),
    "h"   -> BigDecimal(3600000),
  )
  private val Share  = Map("%" -> BigDecimal(1), "1" -> BigDecimal(100))
  private val Count  = Map("{request}" -> BigDecimal(1))
  private val PerSec = Map("{request}/s" -> BigDecimal(1))

  /** One part of an assertion path. A part is a string, and an empty one names nothing: `details("" / "checkout")` matches no
    * recorded request, so it would fail the run for a reason unrelated to what the author asserted — the failure mode upstream
    * closed for `"*"` in `opennfr#55`, which the schema leaves open here because it sets no `minLength`.
    */
  private def pathPart(key: String, value: Json): Either[String, String] =
    value.asString
      .toRight(s"an assertion path part must be a string: `$key` carries a value that is not")
      .flatMap(part =>
        Either.cond(part.nonEmpty, part, s"an assertion path part names a request or a group: `$key` carries an empty one"),
      )

  /** Which requests, per § Selection. `{}` is every request pooled; a bare request name is root-anchored; a hierarchy binds
    * whole at any depth; `"*"` on the request name quantifies and reaches the per-request scope, which carries no path.
    */
  private def scope(selector: Map[String, Json]): Either[String, Scope] = {
    val keys = selector.keySet

    if (keys.isEmpty) Right(Scope.Global)
    else if (!keys.subsetOf(Set(Hierarchy, Request)))
      Left(
        s"selector ${keys.toList.sorted.mkString("[", ", ", "]")} is not an assertion path: Gatling addresses assertions by " +
          "recorded group and request names only",
      )
    else
      selector.get(Request) match {
        case None => selector.get(Hierarchy).fold[Either[String, Scope]](Right(Scope.Global))(hierarchy(_).map(Scope.Group))

        case Some(r) if r.asString.contains(Star) && !selector.contains(Hierarchy) => Right(Scope.ForAll)

        case Some(r) =>
          for {
            groups <- selector
                        .get(Hierarchy)
                        .fold[Either[String, List[String]]](Right(Nil))(hierarchy)
            name   <- pathPart(Request, r)
            _      <- Either.cond(
                        name != Star,
                        (),
                        "a quantified selection cannot carry a path: `\"*\"` reaches the per-request scope, which takes none",
                      )
          } yield Scope.Details(groups :+ name)
      }
  }

  private def hierarchy(h: Json): Either[String, List[String]] =
    h.asArray
      .toRight(s"`$Hierarchy` must be an ordered list of group names")
      .flatMap { parts =>
        if (parts.isEmpty)
          Left(s"`$Hierarchy` must have at least one element; omit the key to say there is no enclosing group")
        else
          parts.toList.partitionMap(pathPart(Hierarchy, _)) match {
            case (Nil, groups)    =>
              Either.cond(
                !groups.contains(Star),
                groups,
                s"a `\"$Star\"` element is a group at that position with any name, and no scope carries a wildcard path part",
              )
            case (reason :: _, _) => Left(reason)
          }
      }

  /** Exact decimal arithmetic on the literal as written. Binary floating point rejects ordinary thresholds such as `1.001 s`
    * that exact arithmetic accepts, and upstream states no arithmetic model (research R4, `opennfr#59`).
    */
  private def canonical(p: Predicate, native: String, factors: Map[String, BigDecimal]): Either[String, BigDecimal] =
    factors
      .get(p.unit)
      .map(p.threshold * _)
      .toRight(s"unit `${p.unit}` is not a unit of $native")

  /** Where the target is a whole number, the converted threshold must be one — refused, never rounded, because rounding moves
    * the bar the author wrote.
    */
  private def whole(p: Predicate, native: String, factors: Map[String, BigDecimal]): Either[String, BigDecimal] =
    canonical(p, native, factors).flatMap { v =>
      Either.cond(
        v.isWhole,
        v,
        s"threshold ${p.threshold} ${p.unit} is $v for $native, whose target is a whole number, and rounding it would move the bar",
      )
    }

  /** Response-time targets are `Int` milliseconds. */
  private def wholeInt(p: Predicate, native: String, factors: Map[String, BigDecimal]): Either[String, Int] =
    whole(p, native, factors).flatMap(v => Either.cond(v.isValidInt, v.toIntExact, outOfRange(p, native, v, "32-bit")))

  /** Count targets are `Long`: a whole count too large for an `Int` is renderable, and refusing it for rounding would be false
    * of it.
    */
  private def wholeLong(p: Predicate, native: String, factors: Map[String, BigDecimal]): Either[String, Long] =
    whole(p, native, factors).flatMap(v => Either.cond(v.isValidLong, v.toLongExact, outOfRange(p, native, v, "64-bit")))

  private def outOfRange(p: Predicate, native: String, converted: BigDecimal, width: String): String =
    s"threshold ${p.threshold} ${p.unit} is $converted for $native, whose target is a $width whole number, and it does not fit"

  /** The operators the tables admit. Validated while resolving, so applying a `Resolved` cannot fail. */
  private def operator(op: String): Either[String, Op] =
    op match {
      case "lt"  => Right(Op.Lt)
      case "lte" => Right(Op.Lte)
      case "gt"  => Right(Op.Gt)
      case "gte" => Right(Op.Gte)
      case "eq"  => Right(Op.Eq)
      case "neq" => Left("operator `neq` has no equivalent: Gatling has no negating condition")
      case other => Left(s"operator `$other` has no equivalent")
    }

  /** Resolve one predicate to the decision both surfaces re-issue, or to the one reason it cannot be made (research R2). */
  def resolve(r: Requirement, p: Predicate): Either[String, Resolved] =
    for {
      sc <- scope(r.selector)
      op <- operator(p.op)
      m  <- measure(sc, p)
    } yield Resolved(sc, m, op)

  /** The metric axis is resolved WITH the scope, because upstream pairs the two in BOTH directions: a group metric only under a
    * group scope, `loadtest.request.duration` under every scope except it. Resolving them independently could express the
    * permitted row but not the reciprocal refusal.
    */
  private def isGroup(sc: Scope): Boolean = sc match {
    case _: Scope.Group => true
    case _              => false
  }

  private def duration(p: Predicate, native: String): Either[String, Measure] = {
    val millis = wholeInt(p, native, Time)
    p.aggregation match {
      case Percentile(n) => millis.map(v => Measure.Percentile(n.toDouble, v))
      case "max"         => millis.map(v => Measure.Max(v))
      case "min"         => millis.map(v => Measure.Min(v))
      case "avg"         => millis.map(v => Measure.Mean(v))
      case "stddev"      => millis.map(v => Measure.StdDev(v))
      case "sum"         => Left(s"aggregation `sum` over a metric has no equivalent: $native offers no sum")
      case other         => Left(s"aggregation `$other` over a metric has no equivalent")
    }
  }

  private def measure(sc: Scope, p: Predicate): Either[String, Measure] =
    (p.metric, p.bad, p.good) match {
      case (_, Some(_), Some(_)) => Left("at most one side of a fraction: `bad` and `good` cannot both be present")
      case (Some(_), Some(_), _) => Left("a metric is measured; a fraction is counted — `metric` cannot be carried with `bad`")
      case (Some(_), _, Some(_)) => Left("a metric is measured; a fraction is counted — `metric` cannot be carried with `good`")

      case (_, _, Some(_)) =>
        Left("`good` has no expressible numerator: a selector matches presence and never absence")

      case (Some(RetiredDuration), None, None) =>
        Left(
          s"metric `$RetiredDuration` was retired in OpenNFR v0.8.0 and is not aliased: it named the vantage, the protocol " +
            s"and the granularity in one string, and it is published by other producers. Write `$RequestDuration` for the " +
            s"duration of one recorded operation, or `$GroupDuration` under a selector naming only a group hierarchy",
        )

      case (Some(metric), None, None) if GroupMetrics.contains(metric) && !isGroup(sc) =>
        Left(
          s"metric `$metric` is admitted only under a selector naming a group hierarchy with no request name: that is " +
            "the only scope that resolves to a group, and a request has no group statistics",
        )

      case (metric, None, None) if isGroup(sc) && !metric.exists(GroupMetrics.contains) =>
        Left(
          metric.fold(
            "a selector naming only a group hierarchy resolves to the group, whose statistics are its own: a predicate with " +
              s"no metric counts requests, which a group scope does not reach — carry `$GroupDuration`",
          )(m =>
            s"metric `$m` is not addressable under a selector naming only a group hierarchy: that path resolves to the group, " +
              s"whose statistics are its own — only `$GroupDuration` is",
          ),
        )

      case (Some(metric), None, None) if GroupMetrics.contains(metric) => duration(p, GroupCumulatedResponseTime)

      case (Some(RequestDuration), None, None) => duration(p, ResponseTime)

      case (Some(metric), None, None) =>
        Left(s"metric `$metric` is not addressable: the assertion DSL reaches response time and request counts only")

      case (None, Some(bad), None) if bad == KoFraction =>
        p.aggregation match {
          case "rate"  => canonical(p, "failedRequests.percent", Share).map(v => Measure.FailedPercent(v.toDouble))
          case "count" => wholeLong(p, "failedRequests.count", Count).map(v => Measure.FailedCount(v))
          case other   => Left(s"aggregation `$other` over a fraction has no equivalent: only a share or a count")
        }

      case (None, Some(bad), None) =>
        Left(
          s"`bad` ${bad.keys.toList.sorted.mkString("{", ", ", "}")} is not `{error.type: \"*\"}`: failedRequests counts KO " +
            "and nothing else, so a filtered numerator has no correspondence",
        )

      case (None, None, None) =>
        p.aggregation match {
          case "count" => wholeLong(p, "allRequests.count", Count).map(v => Measure.AllCount(v))
          case "rate"  => canonical(p, "requestsPerSec", PerSec).map(v => Measure.RequestsPerSec(v.toDouble))
          case other   => Left(s"aggregation `$other` over the requests themselves has no equivalent: only a count or a rate")
        }
    }

  /** Applies a resolved decision through the Scala DSL. Total by construction: every `Measure` carries the target its builder
    * takes, so this needs no catch-all and a new case will not compile until it is handled.
    */
  private[opennfr] def apply(d: Resolved)(implicit configuration: GatlingConfiguration): Assertion = {
    val path: AssertionWithPath = d.scope match {
      case Scope.Global         => global
      case Scope.ForAll         => forAll
      case Scope.Details(parts) => details(AssertionPathParts(parts))
      case Scope.Group(parts)   => details(AssertionPathParts(parts))
    }

    def cmpInt(t: AssertionWithPathAndTarget[Int], v: Int): Assertion          = d.op match {
      case Op.Lt => t.lt(v); case Op.Lte => t.lte(v); case Op.Gt => t.gt(v); case Op.Gte => t.gte(v); case Op.Eq => t.is(v)
    }
    def cmpLong(t: AssertionWithPathAndTarget[Long], v: Long): Assertion       = d.op match {
      case Op.Lt => t.lt(v); case Op.Lte => t.lte(v); case Op.Gt => t.gt(v); case Op.Gte => t.gte(v); case Op.Eq => t.is(v)
    }
    def cmpDouble(t: AssertionWithPathAndTarget[Double], v: Double): Assertion = d.op match {
      case Op.Lt => t.lt(v); case Op.Lte => t.lte(v); case Op.Gt => t.gt(v); case Op.Gte => t.gte(v); case Op.Eq => t.is(v)
    }

    d.measure match {
      case Measure.Percentile(n, v)  => cmpInt(path.responseTime.percentile(n), v)
      case Measure.Max(v)            => cmpInt(path.responseTime.max, v)
      case Measure.Min(v)            => cmpInt(path.responseTime.min, v)
      case Measure.Mean(v)           => cmpInt(path.responseTime.mean, v)
      case Measure.StdDev(v)         => cmpInt(path.responseTime.stdDev, v)
      case Measure.FailedPercent(v)  => cmpDouble(path.failedRequests.percent, v)
      case Measure.FailedCount(v)    => cmpLong(path.failedRequests.count, v)
      case Measure.AllCount(v)       => cmpLong(path.allRequests.count, v)
      case Measure.RequestsPerSec(v) => cmpDouble(path.requestsPerSec, v)
    }
  }

  def render(r: Requirement, p: Predicate)(implicit configuration: GatlingConfiguration): Either[String, Assertion] =
    resolve(r, p).map(apply)
}
