package org.galaxio.gatling.profile

import pureconfig.ConfigReader
import pureconfig.generic.auto._
import pureconfig.generic.semiauto._

import scala.annotation.nowarn

package object http {

  implicit val httpMethodConvert: ConfigReader[HttpMethodConfig] = deriveEnumerationReader[HttpMethodConfig]

  // Legacy HOCON/YAML helpers stay binary-compatible until 2.0.0; migrate callers to ProfileBuilderNew.
  @nowarn("cat=deprecation")
  lazy val buildHttpProfileFromYaml: String => HttpProfileConfig =
    (path: String) => new ProfileBuilder[HttpProfileConfig]().buildFromYaml(path)

  @nowarn("cat=deprecation")
  lazy val buildHttpProfileFromConf: String => HttpProfileConfig =
    (path: String) => new ProfileBuilder[HttpProfileConfig].buildFromConf(path)

}
