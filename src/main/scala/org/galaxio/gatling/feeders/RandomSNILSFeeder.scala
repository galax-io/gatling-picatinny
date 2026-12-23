package org.galaxio.gatling.feeders

import io.gatling.core.feeder.Feeder
import org.galaxio.gatling.feeders.faker.GovIdGenerators

@deprecated("Use org.galaxio.gatling.feeders.faker.Faker.ru.snils with GeneratedFeeder instead", "1.32.0")
object RandomSNILSFeeder {

  /** Creates a feeder that generates a random SNILS (Insurance Number of Individual Ledger Account)
    *
    * SNILS is used only in the Russian Federation (СНИЛС in Russian)
    *
    * @param paramName
    *   feeder's name
    * @return
    *   random string SNILS feeder
    */
  def apply(paramName: String): Feeder[String] =
    feeder[String](paramName)(GovIdGenerators.snils())

}
