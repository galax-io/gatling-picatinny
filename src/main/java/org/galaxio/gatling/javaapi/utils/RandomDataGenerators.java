package org.galaxio.gatling.javaapi.utils;

import org.galaxio.gatling.utils.RandomDataGeneratorsWrapper;

import static scala.jdk.javaapi.CollectionConverters.asScala;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalUnit;
import java.util.List;

public final class RandomDataGenerators {
    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#fromAlphabet} instead.
     */
    @Deprecated(since = "1.32.0")
    public static String randomString(String alphabet, int n) {
        return org.galaxio.gatling.utils.RandomDataGenerators.randomString(alphabet, n);
    }

    public static String digitString(int n) {
        return org.galaxio.gatling.utils.RandomDataGenerators.digitString(n);
    }

    public static String hexString(int n) {
        return org.galaxio.gatling.utils.RandomDataGenerators.hexString(n);
    }

    public static String alphanumericString(int stringLength) {
        return org.galaxio.gatling.utils.RandomDataGenerators.alphanumericString(stringLength);
    }

    public static String randomOnlyLettersString(int stringLength) {
        return org.galaxio.gatling.utils.RandomDataGenerators.lettersString(stringLength);
    }

    public static String randomCyrillicString(int n) {
        return org.galaxio.gatling.utils.RandomDataGenerators.cyrillicString(n);
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#intBetween} instead.
     */
    @Deprecated(since = "1.32.0")
    public static int randomDigit() {
        return RandomDataGeneratorsWrapper.randomIntValueFromJava();
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#intBetween} instead.
     */
    @Deprecated(since = "1.32.0")
    public static int randomDigit(int max) {
        return RandomDataGeneratorsWrapper.randomIntValueFromJava(max);
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#intBetween} instead.
     */
    @Deprecated(since = "1.32.0")
    public static int randomDigit(int min, int max) {
        return RandomDataGeneratorsWrapper.randomIntValueFromJava(min, max);
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#longBetween} instead.
     */
    @Deprecated(since = "1.32.0")
    public static long randomDigit(long max) {
        return RandomDataGeneratorsWrapper.randomLongValueFromJava(max);
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#longBetween} instead.
     */
    @Deprecated(since = "1.32.0")
    public static long randomDigit(long min, long max) {
        return RandomDataGeneratorsWrapper.randomLongValueFromJava(min, max);
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#doubleBetween} instead.
     */
    @Deprecated(since = "1.32.0")
    public static double randomDigit(double max) {
        return RandomDataGeneratorsWrapper.randomDoubleValueFromJava(max);
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#doubleBetween} instead.
     */
    @Deprecated(since = "1.32.0")
    public static double randomDigit(double min, double max) {
        return RandomDataGeneratorsWrapper.randomDoubleValueFromJava(min, max);
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#floatBetween} instead.
     */
    @Deprecated(since = "1.32.0")
    public static float randomDigit(float max) {
        return RandomDataGeneratorsWrapper.randomFloatValueFromJava(max);
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#floatBetween} instead.
     */
    @Deprecated(since = "1.32.0")
    public static float randomDigit(float min, float max) {
        return RandomDataGeneratorsWrapper.randomFloatValueFromJava(min, max);
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#uuidString} instead.
     */
    @Deprecated(since = "1.32.0")
    public static String randomUUID() {
        return org.galaxio.gatling.utils.RandomDataGenerators.randomUUID();
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#pan(List)} instead.
     */
    @Deprecated(since = "1.32.0")
    public static String randomPAN(List<String> bins) {
        return org.galaxio.gatling.utils.RandomDataGenerators.randomPAN(asScala(bins).toSeq());
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#ogrn()} instead.
     */
    @Deprecated(since = "1.32.0")
    public static String randomOGRN() {
        return org.galaxio.gatling.utils.RandomDataGenerators.randomOGRN();
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#ogrnip()} instead.
     */
    @Deprecated(since = "1.32.0")
    public static String randomPSRNSP() {
        return org.galaxio.gatling.utils.RandomDataGenerators.randomPSRNSP();
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#kpp()} instead.
     */
    @Deprecated(since = "1.32.0")
    public static String randomKPP() {
        return org.galaxio.gatling.utils.RandomDataGenerators.randomKPP();
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#innPerson()} instead.
     */
    @Deprecated(since = "1.32.0")
    public static String randomNatITN() {
        return org.galaxio.gatling.utils.RandomDataGenerators.randomNatITN();
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#innCompany()} instead.
     */
    @Deprecated(since = "1.32.0")
    public static String randomJurITN() {
        return org.galaxio.gatling.utils.RandomDataGenerators.randomJurITN();
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#snils()} instead.
     */
    @Deprecated(since = "1.32.0")
    public static String randomSNILS() {
        return org.galaxio.gatling.utils.RandomDataGenerators.randomSNILS();
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#passportRu()} instead.
     */
    @Deprecated(since = "1.32.0")
    public static String randomRusPassport() {
        return org.galaxio.gatling.utils.RandomDataGenerators.randomRusPassport();
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#dateOffset} with
     *     {@link org.galaxio.gatling.javaapi.FakerApi#formatDateTime} instead.
     */
    @Deprecated(since = "1.32.0")
    public static String randomDate(
            int positiveDelta,
            int negativeDelta,
            String datePattern,
            LocalDateTime dateFrom,
            TemporalUnit unit,
            ZoneId timezone) {
        return org.galaxio.gatling.utils.RandomDataGenerators.randomDate(positiveDelta, negativeDelta, datePattern, dateFrom, unit, timezone);
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#dateOffset} with
     *     {@link org.galaxio.gatling.javaapi.FakerApi#formatDateTime} instead.
     */
    @Deprecated(since = "1.32.0")
    public static String randomDate(
            long offsetDate,
            LocalDateTime dateFrom,
            TemporalUnit unit,
            ZoneId timezone
    ) {
        return org.galaxio.gatling.utils.RandomDataGenerators.randomDate(offsetDate, "yyyy-MM-dd", dateFrom, unit, timezone);
    }

    /**
     * @deprecated Use {@link org.galaxio.gatling.javaapi.FakerApi#dateOffset} with
     *     {@link org.galaxio.gatling.javaapi.FakerApi#formatDateTime} instead.
     */
    @Deprecated(since = "1.32.0")
    public static String randomDate(
            long offsetDate,
            String datePattern,
            LocalDateTime dateFrom,
            TemporalUnit unit,
            ZoneId timezone
    ) {
        return org.galaxio.gatling.utils.RandomDataGenerators.randomDate(offsetDate, datePattern, dateFrom, unit, timezone);
    }

    public static String currentDate(DateTimeFormatter datePattern, ZoneId timezone) {
        return org.galaxio.gatling.utils.RandomDataGenerators.currentDate(datePattern, timezone);
    }
}
