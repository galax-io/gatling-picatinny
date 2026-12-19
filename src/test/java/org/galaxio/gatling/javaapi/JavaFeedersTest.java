package org.galaxio.gatling.javaapi;

import static org.galaxio.gatling.javaapi.Feeders.*;
import static org.galaxio.gatling.javaapi.FakerApi.*;

import org.galaxio.gatling.javaapi.utils.phone.TypePhone;

import static io.gatling.javaapi.core.CoreDsl.*;

import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;
import org.galaxio.gatling.javaapi.utils.phone.PhoneFormatBuilder;
import org.galaxio.gatling.utils.phone.PhoneFormat;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;


public class JavaFeedersTest extends Simulation {

    // --- Legacy feeders ---

    Iterator<Map<String, Object>> currentDateFeeder = CurrentDateFeeder("timeShort", DateTimeFormatter.ofPattern("MM:dd"));
    Iterator<Map<String, Object>> currentDateFeeder1 = CurrentDateFeeder("timeShort", DateTimeFormatter.ofPattern("MM:dd"), ZoneId.systemDefault());

    private String myFunction() {
        byte[] array = new byte[7];
        new Random().nextBytes(array);
        return new String(array, StandardCharsets.UTF_8);
    }

    // custom feeder from provided function
    Iterator<Map<String, Object>> customFeeder = CustomFeeder("myParam", this::myFunction);

    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomDateFeeder = RandomDateFeeder("randomDateFeeder",1, 5, "hh:mm:dd", LocalDateTime.of(2020, 1, 9, 9, 0), ChronoUnit.MINUTES, ZoneId.of("Australia/Sydney"));
    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomDateFeeder1 = RandomDateFeeder("randomDateFeeder",1, 5);


    Iterator<Map<String, Object>> randomDateRangeFeeder = RandomDateRangeFeeder("startOfVacation", "endOfVacation", 14L, "yyyy-MM-dd", LocalDateTime.now(), ChronoUnit.DAYS, ZoneId.of("Australia/Sydney"));
    Iterator<Map<String, Object>> randomDateRangeFeeder1 = RandomDateRangeFeeder("startOfVacation", "endOfVacation", 14L);

    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomDigitFeeder = RandomDigitFeeder("randomDigitFeeder");
    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomJurITNFeeder = RandomJurITNFeeder("randomJurITNFeeder");
    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomKPPFeeder = RandomKPPFeeder("randomKPPFeeder");
    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomNatITNFeeder = RandomNatITNFeeder("randomNatITNFeeder");
    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomOGRNFeeder = RandomOGRNFeeder("RandomOGRNFeeder");
    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomPANFeeder = RandomPANFeeder("RandomPANFeeder", "411", "445");

    PhoneFormat ruMobileFormat = PhoneFormatBuilder.apply("+7", 10, Arrays.asList("945", "946"), "+X XXX XXX-XX-XX", Arrays.asList("qwe", "weew"));
    PhoneFormat ruCityPhoneFormat = PhoneFormatBuilder.apply("+7", 10, Arrays.asList("945", "946"), "+X XXX XXX-XX-XX");
    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomPhoneFeeder = RandomPhoneFeeder("randomPhoneFeeder");
    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomPhoneFeeder1 = RandomPhoneFeeder("randomPhoneFeeder", ruMobileFormat, ruCityPhoneFormat);
    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomPhoneFeeder2 = RandomPhoneFeeder("randomPhoneFeeder", TypePhone.E164PhoneNumber(), ruMobileFormat, ruCityPhoneFormat);
    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomPhoneFeeder3 = RandomPhoneFeeder("randomPhoneFeeder", "phoneTemplates/ru.json", TypePhone.PhoneNumber());
    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomPhoneFeeder4 = RandomPhoneFeeder("randomPhoneFeeder", "phoneTemplates/ru.json");

    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomPSRNSPFeeder = RandomPSRNSPFeeder("randomPSRNSPFeeder");

    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomRangeStringFeeder = RandomRangeStringFeeder("randomRangeStringFeeder");
    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomRangeStringFeeder1 = RandomRangeStringFeeder("randomRangeStringFeeder", 1, 5, "abc");

    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomRusPassportFeeder = RandomRusPassportFeeder("randomRusPassportFeeder");
    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomSNILSFeeder = RandomSNILSFeeder("randomSNILSFeeder");

    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomStringFeeder = RandomStringFeeder("randomStringFeeder");
    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomStringFeeder1 = RandomStringFeeder("randomStringFeeder", 1);

    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> randomUUIDFeeder = RandomUUIDFeeder("randomUUIDFeeder");
    @SuppressWarnings("deprecation")
    Iterator<Map<String, Object>> regexFeeder = RegexFeeder("regexFeeder", "[a-z]");

    Iterator<Map<String, Object>> separatedValuesFeeder = SeparatedValuesFeeder.apply("someValues", "v21;v22;v23", ';');
    List<Map<String, Object>> source = Arrays.asList(Map.of("HOSTS","host11,host12"), Map.of("USERS", "user21,user22,user23"));
    Iterator<Map<String, Object>> separatedValuesFeeder1 = SeparatedValuesFeeder.apply("someValues", Arrays.asList("1,two", "3,4"), ',');
    Iterator<Map<String, Object>> separatedValuesFeeder2 = SeparatedValuesFeeder.apply(Optional.of("asd"), source, ',');
    Iterator<Map<String, Object>> separatedValuesFeeder3 = SeparatedValuesFeeder.csv("someValues", "v21;v22;v23");
    Iterator<Map<String, Object>> separatedValuesFeeder4 = SeparatedValuesFeeder.ssv("someValues", "v21;v22;v23");
    Iterator<Map<String, Object>> separatedValuesFeeder5 = SeparatedValuesFeeder.tsv("someValues", "v21;v22;v23");
    Iterator<Map<String, Object>> separatedValuesFeeder6 = SeparatedValuesFeeder.csv("someValues", Arrays.asList("1,two", "3,4"));
    Iterator<Map<String, Object>> separatedValuesFeeder7 = SeparatedValuesFeeder.ssv("someValues", Arrays.asList("1,two", "3,4"));
    Iterator<Map<String, Object>> separatedValuesFeeder8 = SeparatedValuesFeeder.tsv("someValues", Arrays.asList("1,two", "3,4"));
    Iterator<Map<String, Object>> separatedValuesFeeder9 = SeparatedValuesFeeder.csv(Optional.of("asd"), source);
    Iterator<Map<String, Object>> separatedValuesFeeder10 = SeparatedValuesFeeder.ssv(Optional.of("asd"), source);
    Iterator<Map<String, Object>> separatedValuesFeeder11 = SeparatedValuesFeeder.tsv(Optional.of("asd"), source);

    Iterator<Map<String, Object>> sequentialFeeder = SequentialFeeder("sequentialFeeder");
    Iterator<Map<String, Object>> sequentialFeeder1 = SequentialFeeder("sequentialFeeder", 0, 1);

    private final String vaultUrl = System.getenv("vaultUrl");
    private final String secretPath = System.getenv("secretPath");
    private final String roleId = System.getenv("roleId");
    private final String secretId = System.getenv("secretId");
    private final List<String> keys = Arrays.asList("k1", "k2", "k3");
    Iterator<Map<String, Object>> vaultFeeder = VaultFeeder(vaultUrl, secretPath, roleId, secretId, keys);

    // --- Generated feeders (Faker API) ---

    Iterator<Map<String, Object>> generatedUsers = GeneratedFeeder(
            field("userId", uuidString()),
            field("email", email()),
            field("phone", phoneMobile(countryRU(), phoneFormatE164())),
            field("city", city(countryRU())),
            field("jobTitle", jobTitle())
    );

    Iterator<Map<String, Object>> governmentIds = GeneratedFeeder(
            field("inn", innPerson()),
            field("kpp", kpp()),
            field("ogrn", ogrn()),
            field("snils", snils()),
            field("cpf", cpf(true)),
            field("dni", dni())
    );

    Iterator<Map<String, Object>> dates = GeneratedFeeder(
            field("createdAt", formatDate(datePast(30), "yyyy-MM-dd")),
            field("validFrom", formatDate(dateBetween(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30)), "yyyy-MM-dd")),
            field("validTo", formatDate(dateFuture(90), "yyyy-MM-dd")),
            field("expiresAt", formatDateTime(dateOffset(LocalDateTime.of(2026, 1, 1, 0, 0), 0, 5), "yyyy-MM-dd'T'HH:mm:ss")),
            field("retryAfter", formatDateTime(dateOffset(LocalDateTime.of(2026, 1, 1, 0, 0), -3, 3, ChronoUnit.HOURS), "yyyy-MM-dd'T'HH:mm:ss"))
    );

    Iterator<Map<String, Object>> finance = GeneratedFeeder(
            field("pan", pan()),
            field("amount", amount(100.0, 5000.0)),
            field("currency", currency()),
            field("iban", iban(countryDE())),
            field("transactionId", transactionId())
    );

    Iterator<Map<String, Object>> numbers = GeneratedFeeder(
            field("randomInt", intBetween(1, 1000)),
            field("randomLong", longBetween(1L, 1000000L)),
            field("randomFloat", floatBetween(0.0f, 100.0f)),
            field("randomDouble", doubleBetween(0.0, 100.0)),
            field("randomBoolean", booleanValue())
    );

    Iterator<Map<String, Object>> strings = GeneratedFeeder(
            field("alphabeticStr", alphabetic(10)),
            field("alphanumericStr", alphanumeric(12)),
            field("fromAlphabetStr", fromAlphabet("abc", 8)),
            field("lengthBetweenStr", lengthBetween(3, 7, "xyz")),
            field("matchingStr", matching("[A-Z]{2}[0-9]{4}")),
            field("numericStr", numeric(8)),
            field("hexStr", hex(16)),
            field("cyrillicStr", cyrillic(6))
    );

    Iterator<Map<String, Object>> persons = GeneratedFeeder(
            field("firstName", firstName()),
            field("lastName", lastName()),
            field("fullName", fullName())
    );

    Iterator<Map<String, Object>> internetData = GeneratedFeeder(
            field("username", username()),
            field("url", url()),
            field("password", password(20)),
            field("ipv4", ipv4()),
            field("ipv6", ipv6())
    );

    Iterator<Map<String, Object>> locations = GeneratedFeeder(
            field("postalCode", postalCode(countryUS())),
            field("latitude", latitude()),
            field("longitude", longitude())
    );

    Iterator<Map<String, Object>> extendedFinance = GeneratedFeeder(
            field("accountNumber", accountNumber(20)),
            field("bic", bic())
    );

    Iterator<Map<String, Object>> commerce = GeneratedFeeder(
            field("productName", productName()),
            field("category", category()),
            field("sku", sku()),
            field("orderId", orderId())
    );

    Iterator<Map<String, Object>> countrySpecificIds = GeneratedFeeder(
            field("usSSN", ssn()),
            field("gbNINO", nino()),
            field("frNIR", nir()),
            field("esNIF", nif()),
            field("itCodiceFiscale", codiceFiscale()),
            field("deTIN", steueridentifikationsnummer()),
            field("ruInnCompany", innCompany()),
            field("ruOgrnip", ogrnip()),
            field("passportRU", passportRu()),
            field("passportUS", passportNumber(countryUS()))
    );

    Iterator<Map<String, Object>> phones = GeneratedFeeder(
            field("phoneTollFree", phoneTollFree(countryUS()))
    );

    Iterator<Map<String, Object>> loremText = GeneratedFeeder(
            field("loremWord", loremWord()),
            field("loremWords", loremWords(5)),
            field("loremSentence", loremSentence(8))
    );

    Iterator<Map<String, Object>> singleFieldFeeder = GeneratedFeeder("singleInt", intBetween(1, 999));

    // --- Scenario using all feeders ---

    private ScenarioBuilder scenario =
            scenario("scenario")
                    .feed(currentDateFeeder)
                    .feed(currentDateFeeder1)
                    .feed(customFeeder)
                    .feed(randomDateFeeder)
                    .feed(randomDateFeeder1)
                    .feed(randomDateRangeFeeder)
                    .feed(randomDateRangeFeeder1)
                    .feed(randomDigitFeeder)
                    .feed(randomJurITNFeeder)
                    .feed(randomKPPFeeder)
                    .feed(randomNatITNFeeder)
                    .feed(randomOGRNFeeder)
                    .feed(randomPANFeeder)
                    .feed(randomPhoneFeeder)
                    .feed(randomPhoneFeeder1)
                    .feed(randomPhoneFeeder2)
                    .feed(randomPhoneFeeder3)
                    .feed(randomPhoneFeeder4)
                    .feed(randomPSRNSPFeeder)
                    .feed(randomRangeStringFeeder)
                    .feed(randomRangeStringFeeder1)
                    .feed(randomRusPassportFeeder)
                    .feed(randomSNILSFeeder)
                    .feed(randomStringFeeder)
                    .feed(randomStringFeeder1)
                    .feed(randomUUIDFeeder)
                    .feed(regexFeeder)
                    .feed(separatedValuesFeeder)
                    .feed(separatedValuesFeeder1)
                    .feed(separatedValuesFeeder2)
                    .feed(separatedValuesFeeder3)
                    .feed(separatedValuesFeeder4)
                    .feed(separatedValuesFeeder5)
                    .feed(separatedValuesFeeder6)
                    .feed(separatedValuesFeeder7)
                    .feed(separatedValuesFeeder8)
                    .feed(separatedValuesFeeder9)
                    .feed(separatedValuesFeeder10)
                    .feed(separatedValuesFeeder11)
                    .feed(sequentialFeeder)
                    .feed(sequentialFeeder1)
                    .feed(vaultFeeder)
                    .feed(generatedUsers)
                    .feed(governmentIds)
                    .feed(dates)
                    .feed(finance)
                    .feed(numbers)
                    .feed(strings)
                    .feed(persons)
                    .feed(internetData)
                    .feed(locations)
                    .feed(extendedFinance)
                    .feed(commerce)
                    .feed(countrySpecificIds)
                    .feed(phones)
                    .feed(loremText)
                    .feed(singleFieldFeeder);
}
