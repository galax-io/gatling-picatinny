package org.galaxio.gatling.javaapi;

import br.com.caelum.stella.validation.CPFValidator;
import org.galaxio.gatling.feeders.faker.Generator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Facade delegation: {@code FakerApi.cpf} must hand out what the Scala {@code Faker.br.cpf} generates,
 * valid CPFs whose first digit ranges over 0-9, leading zero included.
 */
@DisplayName("FakerApi.cpf delegates to Faker.br.cpf")
class JavaFakerCpfDelegationTest {

    private static final int SAMPLES = 1_000;
    private static final String RAW = "\\d{11}";
    private static final String FORMATTED = "\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}";

    private static List<String> sample(Supplier<Generator<String>> generator) {
        return IntStream.range(0, SAMPLES).mapToObj(i -> generator.get().sample()).collect(Collectors.toList());
    }

    private static void assertCpfs(List<String> values, boolean formatted) {
        CPFValidator accepting = new CPFValidator(formatted);
        CPFValidator rejecting = new CPFValidator(!formatted);
        assertThat(values).hasSize(SAMPLES);
        for (String value : values) {
            assertThat(value).matches(formatted ? FORMATTED : RAW);
            accepting.assertValid(value);
            assertThatThrownBy(() -> rejecting.assertValid(value)).isInstanceOf(RuntimeException.class);
        }
        assertThat(values).anyMatch(value -> value.startsWith("0"));
    }

    @Test
    @DisplayName("cpf() gives raw valid CPFs, some with a leading zero")
    void cpfWithoutArgumentIsRaw() {
        assertCpfs(sample(FakerApi::cpf), false);
    }

    @Test
    @DisplayName("cpf(false) gives raw valid CPFs, some with a leading zero")
    void cpfNotFormattedIsRaw() {
        assertCpfs(sample(() -> FakerApi.cpf(false)), false);
    }

    @Test
    @DisplayName("cpf(true) gives formatted valid CPFs, some with a leading zero")
    void cpfFormattedIsFormatted() {
        assertCpfs(sample(() -> FakerApi.cpf(true)), true);
    }
}
