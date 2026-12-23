package org.galaxio.gatling.profile

import pureconfig.ConfigReader
import pureconfig.generic.auto._
import pureconfig.generic.semiauto._

package object http {

  implicit val httpMethodConvert: ConfigReader[HttpMethodConfig] = deriveEnumerationReader[HttpMethodConfig]

  @deprecated("Use ProfileBuilderNew instead", "1.32.0")
  lazy val buildHttpProfileFromYaml: String => HttpProfileConfig =
    (path: String) => new ProfileBuilder[HttpProfileConfig]().buildFromYaml(path)

  @deprecated("Use ProfileBuilderNew instead", "1.32.0")
  lazy val buildHttpProfileFromConf: String => HttpProfileConfig =
    (path: String) => new ProfileBuilder[HttpProfileConfig].buildFromConf(path)

}
