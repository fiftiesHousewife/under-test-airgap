package io.github.fiftieshousewife.airgap.localstart.explore.creates.allowed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.declared.Declared;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The fields a validator requires and a try didn't send: those of the top level whose last part no field sent has,
// typed by their checks, each with a value meeting them when they bound a number or close a set
class CheckedRequiredTest {

    private static Declared required(final List<String> allowed, final Map<String, String> limits) {
        return new Declared(true, limits, allowed);
    }

    @Test
    void addsEachTopLevelFieldTheCodeRequiresThatNoFieldSentEndsIn() {
        final Map<String, Declared> checks = new LinkedHashMap<>();
        checks.put("startDay", required(List.of(), Map.of("minimum", "5", "maximum", "28")));
        checks.put("frequency", required(List.of("2", "3"), Collections.emptyMap()));
        checks.put("reference", required(List.of(), Map.of("maxLength", "20")));
        checks.put("currency", required(List.of(), Map.of("maxLength", "3")));
        checks.put("charges.amount", required(List.of(), Map.of("minimum", "0")));
        checks.put("note", new Declared(false, Collections.emptyMap(), List.of()));

        assertAll(() -> assertThat(CheckedRequired.of(List.of("loan.currency"), checks)).containsExactly(
                        entry("startDay", "number"), entry("frequency", "integer"), entry("reference", "string")),
                () -> assertThat(CheckedRequired.example(checks.get("startDay"))).contains("5"),
                () -> assertThat(CheckedRequired.example(checks.get("frequency"))).contains("2"),
                () -> assertThat(CheckedRequired.example(checks.get("reference"))).isEmpty());
    }
}
