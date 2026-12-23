package org.galaxio.gatling.javaapi;

import java.time.temporal.ChronoUnit;
import java.util.*;
import java.time.*;
import java.time.temporal.TemporalUnit;
import java.time.format.DateTimeFormatter;

import static scala.jdk.javaapi.CollectionConverters.asScala;

import org.galaxio.gatling.feeders.faker.Field;
import org.galaxio.gatling.feeders.faker.Generator;
import org.galaxio.gatling.utils.phone.PhoneFormat;
import org.galaxio.gatling.utils.phone.TypePhone;
import scala.Function0;
import scala.Option;

import static org.galaxio.gatling.javaapi.internal.Feeders.*;

public final class Feeders {

    private Feeders() {
    }

    public static Iterator<Map<String, Object>> CurrentDateFeeder(String paramName, DateTimeFormatter datePattern, ZoneId timezone) {
        return toJavaFeeder(org.galaxio.gatling.feeders.CurrentDateFeeder.apply(paramName, datePattern, timezone));
    }

    public static Iterator<Map<String, Object>> CurrentDateFeeder(String paramName, DateTimeFormatter datePattern) {
        return CurrentDateFeeder(paramName, datePattern, ZoneId.systemDefault());
    }

    public static <T> Iterator<Map<String, Object>> CustomFeeder(String paramName, Function0<T> f) {
        return toJavaFeeder(
                org.galaxio.gatling.feeders.CustomFeeder.apply(paramName, f)
        );
    }

    /**
     * @deprecated Use {@link FakerApi#dateOffset} with {@link FakerApi#formatDateTime} and {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomDateFeeder(
            String paramName,
            Integer positiveDaysDelta,
            Integer negativeDaysDelta,
            String datePattern,
            LocalDateTime dateFrom,
            TemporalUnit unit,
            ZoneId timezone
    ) {
        return toJavaFeeder(
                org.galaxio.gatling.feeders.RandomDateFeeder.apply(
                        paramName,
                        positiveDaysDelta,
                        negativeDaysDelta,
                        datePattern,
                        dateFrom,
                        unit,
                        timezone
                )
        );
    }

    /**
     * @deprecated Use {@link FakerApi#dateOffset} with {@link FakerApi#formatDateTime} and {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomDateFeeder(
            String paramName,
            Integer positiveDaysDelta,
            Integer negativeDaysDelta
    ) {
        return RandomDateFeeder(
                paramName,
                positiveDaysDelta,
                negativeDaysDelta,
                "yyyy-MM-dd",
                LocalDateTime.now(),
                ChronoUnit.DAYS,
                ZoneId.systemDefault()
        );
    }

    @SuppressWarnings("deprecation")
    public static Iterator<Map<String, Object>> RandomDateRangeFeeder(
            String paramNameFrom,
            String paramNameTo,
            Long offsetDate,
            String datePattern,
            LocalDateTime dateFrom,
            TemporalUnit unit,
            ZoneId timezone
    ) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomDateRangeFeeder.apply(paramNameFrom, paramNameTo, offsetDate, datePattern, dateFrom, unit, timezone));
    }

    public static Iterator<Map<String, Object>> RandomDateRangeFeeder(
            String paramNameFrom,
            String paramNameTo,
            Long offsetDate
    ) {
        return RandomDateRangeFeeder(paramNameFrom, paramNameTo, offsetDate, "yyyy-MM-dd", LocalDateTime.now(), ChronoUnit.DAYS, ZoneId.systemDefault());
    }

    /**
     * @deprecated Use {@link FakerApi#intBetween}, {@link FakerApi#longBetween}, {@link FakerApi#floatBetween}, or
     *     {@link FakerApi#doubleBetween} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomDigitFeeder(String paramName) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomDigitFeeder.apply(paramName));
    }

    /**
     * @deprecated Use {@link FakerApi#innCompany()} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomJurITNFeeder(String paramName) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomJurITNFeeder.apply(paramName));
    }

    /**
     * @deprecated Use {@link FakerApi#kpp()} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomKPPFeeder(String paramName) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomKPPFeeder.apply(paramName));
    }

    /**
     * @deprecated Use {@link FakerApi#innPerson()} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomNatITNFeeder(String paramName) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomNatITNFeeder.apply(paramName));
    }

    /**
     * @deprecated Use {@link FakerApi#ogrn()} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomOGRNFeeder(String paramName) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomOGRNFeeder.apply(paramName));
    }

    /**
     * @deprecated Use {@link FakerApi#pan(List)} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomPANFeeder(String paramName, String... bins) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomPANFeeder.apply(paramName, asScala(Arrays.asList(bins)).toSeq()));
    }

    /**
     * @deprecated Use {@link FakerApi#phoneMobile} or {@link FakerApi#phoneTollFree} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomPhoneFeeder(String paramName) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomPhoneFeeder.apply(paramName));
    }

    /**
     * @deprecated Use {@link FakerApi#phoneMobile} or {@link FakerApi#phoneTollFree} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomPhoneFeeder(String paramName, PhoneFormat... formats) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomPhoneFeeder.apply(paramName, asScala(Arrays.asList(formats)).toSeq()));
    }

    /**
     * @deprecated Use {@link FakerApi#phoneMobile} or {@link FakerApi#phoneTollFree} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomPhoneFeeder(String paramName, TypePhone.TypePhone typePhone, PhoneFormat... formats) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomPhoneFeeder.apply(paramName, typePhone, asScala(Arrays.asList(formats)).toSeq()));
    }

    /**
     * @deprecated Use {@link FakerApi#phoneMobile} or {@link FakerApi#phoneTollFree} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomPhoneFeeder(String paramName, String formatsPath, TypePhone.TypePhone typePhone) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomPhoneFeeder.apply(paramName, formatsPath, typePhone));
    }

    /**
     * @deprecated Use {@link FakerApi#phoneMobile} or {@link FakerApi#phoneTollFree} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomPhoneFeeder(String paramName, String formatsPath) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomPhoneFeeder.apply(paramName, formatsPath));
    }

    /**
     * @deprecated Use {@link FakerApi#ogrnip()} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomPSRNSPFeeder(String paramName) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomPSRNSPFeeder.apply(paramName));
    }

    /**
     * @deprecated Use {@link FakerApi#lengthBetween} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomRangeStringFeeder(String paramName, Integer from, Integer to, String alphabet) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomRangeStringFeeder.apply(paramName, from, to, alphabet));
    }

    /**
     * @deprecated Use {@link FakerApi#lengthBetween} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomRangeStringFeeder(String paramName) {
        String alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789@#%\"&*()_-+={}<>?|:[].~";
        return RandomRangeStringFeeder(paramName, 10, 15, alphabet);
    }

    /**
     * @deprecated Use {@link FakerApi#passportRu()} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomRusPassportFeeder(String paramName) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomRusPassportFeeder.apply(paramName));
    }

    /**
     * @deprecated Use {@link FakerApi#snils()} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomSNILSFeeder(String paramName) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomSNILSFeeder.apply(paramName));
    }

    /**
     * @deprecated Use {@link FakerApi#alphanumeric} or {@link FakerApi#fromAlphabet} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomStringFeeder(String paramName, Integer paramLength) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomStringFeeder.apply(paramName, paramLength));
    }

    /**
     * @deprecated Use {@link FakerApi#alphanumeric} or {@link FakerApi#fromAlphabet} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomStringFeeder(String paramName) {
        return RandomStringFeeder(paramName, 10);
    }

    /**
     * @deprecated Use {@link FakerApi#uuidString()} with {@link #GeneratedFeeder} instead.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RandomUUIDFeeder(String paramName) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RandomUUIDFeeder.apply(paramName));
    }

    /**
     * @deprecated Use {@link FakerApi#matching} with {@link #GeneratedFeeder} instead. RegexFeeder now samples random values
     *     rather than preserving iterator order.
     */
    @Deprecated(since = "1.32.0")
    public static Iterator<Map<String, Object>> RegexFeeder(String paramName, String regex) {
        return toJavaFeeder(org.galaxio.gatling.feeders.RegexFeeder.apply(paramName, regex));
    }

    public static final class SeparatedValuesFeeder {
        private static final char commaSeparator = ',';
        private static final char SemicolonSeparator = ';';
        private static final char TabulationSeparator = '\t';

        public static Iterator<Map<String, Object>> apply(String paramName, String source, char separator) {
            return toJavaFeeder(org.galaxio.gatling.feeders.SeparatedValuesFeeder.apply(paramName, source, separator));
        }

        public static Iterator<Map<String, Object>> apply(String paramName, List<String> source, char separator) {
            return toJavaFeeder(org.galaxio.gatling.feeders.SeparatedValuesFeeder.apply(paramName, asScala(source).toSeq(), separator));
        }

        public static Iterator<Map<String, Object>> apply(Optional<String> paramPrefix, List<Map<String, Object>> source, char separator) {
            Option<String> _paramPrefix = toScalaOption(paramPrefix);

            return toJavaFeeder(org.galaxio.gatling.feeders.SeparatedValuesFeeder.apply(_paramPrefix, toScala(source), separator));
        }

        public static Iterator<Map<String, Object>> csv(String paramName, String source) {
            return apply(paramName, source, commaSeparator);
        }

        public static Iterator<Map<String, Object>> ssv(String paramName, String source) {
            return apply(paramName, source, SemicolonSeparator);
        }

        public static Iterator<Map<String, Object>> tsv(String paramName, String source) {
            return apply(paramName, source, TabulationSeparator);
        }

        public static Iterator<Map<String, Object>> csv(String paramName, List<String> source) {
            return apply(paramName, source, commaSeparator);
        }

        public static Iterator<Map<String, Object>> ssv(String paramName, List<String> source) {
            return apply(paramName, source, SemicolonSeparator);
        }

        public static Iterator<Map<String, Object>> tsv(String paramName, List<String> source) {
            return apply(paramName, source, TabulationSeparator);
        }

        public static Iterator<Map<String, Object>> csv(Optional<String> paramPrefix, List<Map<String, Object>> source) {
            return apply(paramPrefix, source, commaSeparator);
        }

        public static Iterator<Map<String, Object>> ssv(Optional<String> paramPrefix, List<Map<String, Object>> source) {
            return apply(paramPrefix, source, SemicolonSeparator);
        }

        public static Iterator<Map<String, Object>> tsv(Optional<String> paramPrefix, List<Map<String, Object>> source) {
            return apply(paramPrefix, source, TabulationSeparator);
        }

    }

    public static Iterator<Map<String, Object>> SequentialFeeder(String paramName, Integer start, Integer step) {
        return toJavaFeeder(org.galaxio.gatling.feeders.SequentialFeeder.apply(paramName, start, step));
    }

    public static Iterator<Map<String, Object>> SequentialFeeder(String paramName) {
        return SequentialFeeder(paramName, 0, 1);
    }

    public static Iterator<Map<String, Object>> VaultFeeder(
            String vaultUrl,
            String secretPath,
            String roleId,
            String secretId,
            List<String> keys
    ) {
        return VaultFeeder(vaultUrl, secretPath, roleId, secretId, keys, 5L);
    }

    public static Iterator<Map<String, Object>> VaultFeeder(
            String vaultUrl,
            String secretPath,
            String roleId,
            String secretId,
            List<String> keys,
            long timeoutInSeconds
    ) {
        return toJavaFeeder(org.galaxio.gatling.feeders.VaultFeeder.apply(vaultUrl, secretPath, roleId, secretId, asScala(keys).toList(), timeoutInSeconds));
    }

    public static Iterator<Map<String, Object>> VaultFeederWithToken(
            String vaultUrl,
            String secretPath,
            String vaultToken,
            List<String> keys
    ) {
        return VaultFeederWithToken(vaultUrl, secretPath, vaultToken, keys, 5L);
    }

    public static Iterator<Map<String, Object>> VaultFeederWithToken(
            String vaultUrl,
            String secretPath,
            String vaultToken,
            List<String> keys,
            long timeoutInSeconds
    ) {
        return toJavaFeeder(org.galaxio.gatling.feeders.VaultFeeder.withToken(vaultUrl, secretPath, vaultToken, asScala(keys).toList(), timeoutInSeconds));
    }

    /** Strategy constants for use with {@link #VaultFeederFromPaths}. */
    public static final org.galaxio.gatling.feeders.DuplicateKeyStrategy FAIL_ON_DUPLICATE =
            org.galaxio.gatling.feeders.DuplicateKeyStrategy.FailOnDuplicate$.MODULE$;
    public static final org.galaxio.gatling.feeders.DuplicateKeyStrategy LAST_WINS =
            org.galaxio.gatling.feeders.DuplicateKeyStrategy.LastWins$.MODULE$;
    public static final org.galaxio.gatling.feeders.DuplicateKeyStrategy FIRST_WINS =
            org.galaxio.gatling.feeders.DuplicateKeyStrategy.FirstWins$.MODULE$;

    /**
     * Fetches secrets from multiple Vault paths and merges them into a single feeder record.
     *
     * <p>Paths are supplied as an ordered list of entries so that {@code LAST_WINS} and
     * {@code FIRST_WINS} strategies are deterministic.  Use {@code List.of(Map.entry(path, keys), ...)}
     * or build an explicit {@link java.util.ArrayList} when order matters.
     */
    public static Iterator<Map<String, Object>> VaultFeederFromPaths(
            String vaultUrl,
            String roleId,
            String secretId,
            List<Map.Entry<String, List<String>>> paths
    ) {
        return VaultFeederFromPaths(vaultUrl, roleId, secretId, paths, FAIL_ON_DUPLICATE, 5L);
    }

    public static Iterator<Map<String, Object>> VaultFeederFromPaths(
            String vaultUrl,
            String roleId,
            String secretId,
            List<Map.Entry<String, List<String>>> paths,
            org.galaxio.gatling.feeders.DuplicateKeyStrategy onDuplicate
    ) {
        return VaultFeederFromPaths(vaultUrl, roleId, secretId, paths, onDuplicate, 5L);
    }

    public static Iterator<Map<String, Object>> VaultFeederFromPaths(
            String vaultUrl,
            String roleId,
            String secretId,
            List<Map.Entry<String, List<String>>> paths,
            org.galaxio.gatling.feeders.DuplicateKeyStrategy onDuplicate,
            long timeoutInSeconds
    ) {
        var entries = new java.util.ArrayList<scala.Tuple2<String, scala.collection.immutable.List<String>>>();
        for (var entry : paths) {
            entries.add(new scala.Tuple2<>(entry.getKey(), asScala(entry.getValue()).toList()));
        }
        return toJavaFeeder(org.galaxio.gatling.feeders.VaultFeeder.fromPaths(vaultUrl, roleId, secretId, asScala(entries).toList(), onDuplicate, timeoutInSeconds));
    }

    @SafeVarargs
    public static Iterator<Map<String, Object>> GeneratedFeeder(Field<?>... fields) {
        return generatedFeeder(Arrays.asList(fields));
    }

    public static <A> Iterator<Map<String, Object>> GeneratedFeeder(String name, Generator<A> generator) {
        return generatedFeederSingle(name, generator);
    }
}
