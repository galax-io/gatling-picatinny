package org.galaxio.gatling.feeders

import com.typesafe.scalalogging.LazyLogging
import io.gatling.core.feeder.Record
import org.galaxio.gatling.utils.{HttpClientException, HttpGetter, HttpMethod, THttpClient}
import org.json4s.native.JsonMethods
import org.json4s.{DefaultFormats, Formats, JValue}

/** Creates a one-record feeder from a JSON HTTP endpoint.
  *
  * Use this for small configuration or test-data APIs. Non-string top-level fields (numbers, booleans, null) are converted to
  * their string representation; richer JSON transformations should be performed before values reach the feeder boundary.
  */
object HttpJsonFeeder extends LazyLogging {

  private lazy val sharedClient: THttpClient = THttpClient()
  private implicit val formats: Formats      = DefaultFormats

  /** Fetches JSON from an HTTP GET endpoint and extracts selected top-level fields into a feeder record. If none of the
    * requested keys is found, a warning is logged and the record is empty.
    *
    * @param url
    *   full URL to fetch
    * @param keys
    *   top-level JSON field names to extract
    * @param headers
    *   optional HTTP headers as alternating `name, value, name, value, ...`
    * @throws org.galaxio.gatling.utils.HttpClientException
    *   if the response status is not 2xx; the message holds the URL without its credentials, query values and fragment, and up
    *   to 500 characters of the body
    */
  def apply(
      url: String,
      keys: List[String],
      headers: Seq[String] = Seq.empty,
  ): IndexedSeq[Record[String]] =
    fetch(sharedClient, url, keys, headers)

  /** Fetch + parse against an injected HTTP seam. Production calls go through [[sharedClient]]; tests pass a mocked
    * [[HttpGetter]] so the JSON extraction logic is exercised without a real server.
    */
  private[feeders] def fetch(
      client: HttpGetter,
      url: String,
      keys: List[String],
      headers: Seq[String],
  ): IndexedSeq[Record[String]] = {
    require(url.nonEmpty, "URL must be non-empty")
    val validKeys = Option(keys).getOrElse(throw new IllegalArgumentException("requirement failed: Keys list must not be null"))

    val result = client.get(url, headers)
    if (!result.isSuccess) throw HttpClientException(HttpMethod.Get, url, result.statusCode, result.body)

    val data   = extractFields(JsonMethods.parse(result.body))
    val keySet = validKeys.toSet
    val record = data.view.filterKeys(keySet.contains).toMap
    if (record.isEmpty && validKeys.nonEmpty)
      logger.warn(
        s"None of the requested keys [${validKeys.mkString(", ")}] were found in the JSON response. " +
          s"Available keys: [${data.keys.mkString(", ")}]",
      )

    IndexedSeq(record)
  }

  private def extractFields(json: JValue): Record[String] =
    json
      .extract[Map[String, Any]]
      .view
      .mapValues {
        case null => "null"
        case v    => v.toString
      }
      .toMap
}
