package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed.FieldValuesTest.BODY;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed.FieldValuesTest.TERM;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed.FieldValuesTest.rule;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed.FieldValuesTest.typed;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TypedFieldValuesTest {

    @Test
    @DisplayName("A number sent to a field the document types as text is brought into the code's bounds as a number")
    void fitsANumberInATextFieldToItsBounds() {
        assertThat(typed(Map.of(TERM.getText(), "string"), rule("maximum", "36")).chosen(TERM, "6037", BODY))
                .hasValueSatisfying(value -> assertThat(Integer.parseInt(value)).isBetween(0, 36));
    }

    @Test
    @DisplayName("A field of a type other than text, a number or a boolean isn't offered a closed set's names")
    void offersNoConstantNameToADateField() {
        assertThat(typed(Map.of(TERM.getText(), "date"), rule("enum", "ACTIVE")).chosen(TERM, "2026-12-17", BODY))
                .isEmpty();
    }
}
