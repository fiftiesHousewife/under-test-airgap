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
                () -> assertThat(fitted("^[A-Z]{3}$", "agacsw")).isEqualTo("AAA"),
                () -> assertThat(fitted("^\\d{4}-\\d{2}$", "agacsw")).isEqualTo("0000-00"),
                () -> assertThat(fitted("^[a-z]+$", "agacsw")).isEqualTo("agacsw"),
                () -> assertThat(fitted("([", "agacsw")).isEqualTo("agacsw"),
                () -> assertThat(fitted("[A-Z]", "agacsw")).isEqualTo("agacswA"),
                () -> assertThat(fitted("\\d", "agacsw")).isEqualTo("agacsw0"),
                () -> assertThat(fitted("^[0-9]{4}$", "agacsw")).isEqualTo("0000"));
    }

    @Test
    @DisplayName("A pattern of fixed parts is met exactly, the value kept at the start where the pattern allows it")
    void meetsAPatternOfFixedParts() {
        assertAll(
                () -> assertThat(fitted("^[A-Z]{2}\\d{6}$", "agacsw")).isEqualTo("AA000000"),
                () -> assertThat(fitted("^[a-z]+-\\d{3}$", "agacsw")).isEqualTo("agacsw-000"),
                () -> assertThat(fitted("^(?:[a-z]{2})\"[0-9]\"$", "x")).isEqualTo("xa\"0\""),
                () -> assertThat(fitted("^\\bab$", "x")).isEqualTo("x"));
    }

    @Test
    @DisplayName("Text made to match a pattern stays within the field's lengths")
    void keepsTheFieldsLengths() {
        assertThat(AllowedValues.fittedTo("string", Map.of("pattern", "^[a-z]+$", "minLength", "6"), "AB1"))
                .isEqualTo("aaaaaa");
    }

    @Test
    @DisplayName("The value source sends a field text that matches its pattern")
    void choosesTextThatMatchesThePattern() {
        assertThat(FieldValuesTest.valuesOf(FieldValuesTest.rule("pattern", "^[A-Z]+$"))
                .chosen(FieldPath.of("loan.term"), "ab12", RequestValues.none())).contains("A");
    }
}
