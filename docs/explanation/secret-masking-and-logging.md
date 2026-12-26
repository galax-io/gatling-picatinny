# How Secret Redaction and Logging Work

Picatinny's logging and secret-masking design (`v1.23.0`+) resolves two recurring problems in load-test libraries: classpath logging collisions and accidental credential leakage in CI logs.

## Why Picatinny Ships No `logback.xml`

If a published dependency includes `logback.xml` on its compile/runtime classpath, SLF4J/Logback emits `"Resource [logback.xml] occurs multiple times on the classpath"` whenever the consumer project also defines one, and the winner depends on classpath order.

To keep consumers in control, Picatinny delegates all output to SLF4J (`scala-logging`) and ships no `logback.xml`. The startup banner and JVM diagnostics emit as a **single multi-line `INFO` event** under the dedicated logger `org.galaxio.gatling.diagnostics`. Binding that logger to a prefix-free `%msg%n` appender with `additivity="false"` preserves ASCII chart alignment while leaving the rest of the application's log format untouched.

Separating *whether* output is generated (`picatinny.startup.banner.enabled`, `picatinny.diagnostics.enabled`) from *how* it is formatted (`logback.xml`) avoids toggling log levels in CI scripts.

## Why Secret Masking Uses Last-Segment Whole-Word Matching

Prior to `v1.23.0`, masking checked whether a configuration path contained a sensitive substring anywhere in its name. That produced both false positives and dangerous misses:

- **False positives:** Benign configuration names like `tokenBucketSize`, `apiKeyboard`, or `tenant.secretariat` were redacted because they contained `token`, `apiKey`, or `secret` as prefixes or substrings.
- **False negatives and block leaks:** When a caller read a nested `Config` block via `getConfigParam`, stringifying the whole block under a benign parent key (for example `service.config`) could expose child keys such as `service.config.password` in clear text.

Picatinny's secret redaction fixes both issues with three coordinated mechanisms:

1. **Leaf-by-leaf inspection:** Nested config blocks are iterated via `entrySet()` so every nested leaf key is evaluated against its own full path.
2. **Last-segment word splitting (`Locale.ROOT`):** The last segment (after `.` or `/`) is split on camelCase, `_`, and `-` boundaries and lowercased with `Locale.ROOT` (preventing locale-specific case bugs such as Turkish/Azeri `I` lowercasing to dotless `ı` on keys like `AUTHORIZATION` or `API_KEY`).
3. **Three-tier matching:**
   - **Compound terms** (`apikey`, `privatekey`, `clientsecret`, `accesskey`, `secretkey`, plus user-configured `picatinny.redaction.additionalSensitiveKeys`) match contiguous suffix-anchored word runs.
   - **Strong standalone words** (`password`, `secret`, `token`, `bearer`, etc.) mask the value *unless* immediately followed by a benign structural tail (`bucket`, `size`, `count`, `limit`, `length`, `timeout`, `ttl`, `interval`, `expiry`, `rotation`, `age`). Ambiguous tails like `id` or `name` are excluded so `secret_id` stays masked.
   - **Suffix floor:** A joined segment ending in a strong or compound term (such as `dbpassword` or `accesstoken`) is still masked, ensuring no regression on separator-less names while keeping prefix compounds like `tokenBucketSize` visible.

A benign key can still carry a credential inside its value, so URL userinfo (`user:<password>@`) is also masked in logged config values, in JVM arguments, in the `baseUrl` of the startup banner, and in the `VaultFeeder` plaintext-HTTP warning. In addition, `Utility.diagnostics()` masks sensitive `-Dkey=value` / `-Dkey:value` JVM arguments using the same config-aware masking rules, and `SigningKey.toString` renders `StringSecret(******)` / `AsymmetricKey(******)`.
