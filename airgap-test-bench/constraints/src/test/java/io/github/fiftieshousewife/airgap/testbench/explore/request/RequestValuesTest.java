package io.github.fiftieshousewife.airgap.testbench.explore.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RequestValuesTest {

    private static final FieldPath TERM = FieldPath.of("loan.term");
    private static final FieldPath KIND = FieldPath.of("loan.kind");

    @Test
    @DisplayName("A field given a NULL value isn't sent, and values with another field's value leave the first alone")
    void leavesOutAFieldWithNoValueAndCopiesOnChange() {
        final Map<String, String> byPath = new HashMap<>();
        byPath.put("loan.term", "12");
        byPath.put("loan.kind", null);
        final RequestValues values = RequestValues.of(byPath);
        final RequestValues changed = values.with(KIND, "FLAT");

        assertAll(
                () -> assertThat(values.valueOf(TERM)).contains("12"),
                () -> assertThat(values.has(KIND)).isFalse(),
                () -> assertThat(values.paths()).containsExactly(TERM),
                () -> assertThat(changed.valueOf(KIND)).contains("FLAT"),
                () -> assertThat(RequestValues.none().paths()).isEmpty());
    }
}
