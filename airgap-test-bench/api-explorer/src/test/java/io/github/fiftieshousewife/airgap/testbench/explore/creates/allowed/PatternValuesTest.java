package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PatternValuesTest {

    private static final String PASSWORD = "^(?!.*(.)\\1)(?!.*\\s)(?=.*\\d)(?=.*[a-z])(?=.*[A-Z])(?=.*\\W).{12,50}$";

    private static String fitted(final String pattern, final String value) {
        return AllowedValues.fittedTo("string", Map.of("pattern", pattern), value);
    }

    @Test
    @DisplayName("Text outside a pattern is made to match it, the value sent kept at its start where it can be")
    void makesTextMatchAPattern() {
        assertAll(
                () -> assertThat(fitted(PASSWORD, "agacsw")).matches(Pattern.compile(PASSWORD)).startsWith("agacsw"),
                () -> assertThat(fitted("^[A-Z]{3}$", "agacsw")).isEqualTo("ABC"),
                () -> assertThat(fitted("^\\d{4}-\\d{2}$", "agacsw")).isEqualTo("agacsw"),
                () -> assertThat(fitted("^[a-z]+$", "agacsw")).isEqualTo("agacsw"),
                () -> assertThat(fitted("([", "agacsw")).isEqualTo("agacsw"),
                () -> assertThat(fitted("[A-Z]", "agacsw")).isEqualTo("agacswAB"),
                () -> assertThat(fitted("\\d", "agacsw")).isEqualTo("agacsw01"),
                () -> assertThat(fitted("^[0-9]{4}$", "agacsw")).isEqualTo("0123"));
    }

    @Test
    @DisplayName("Text made to match a pattern stays within the field's lengths")
    void keepsTheFieldsLengths() {
        assertThat(AllowedValues.fittedTo("string", Map.of("pattern", "^[a-z]+$", "minLength", "6"), "AB1"))
                .isEqualTo("abcdef");
    }

    @Test
    @DisplayName("The value source sends a field text that matches its pattern")
    void choosesTextThatMatchesThePattern() {
        assertThat(FieldValuesTest.valuesOf(FieldValuesTest.rule("pattern", "^[A-Z]+$"))
                .chosen(FieldPath.of("loan.term"), "ab12", RequestValues.none())).contains("A");
    }
}
