package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AcceptedNamesTest {

    private static final List<String> SUPPORTED = List.of("name", "frequency", "termInMonths");

    @Test
    @DisplayName("A field the code's set of supported names lacks is refused at the level the names were looked up")
    void refusesTheFieldsTheSupportedNamesLack() {
        final Map<String, String> body = Map.of("name", "a3k9", "frequency", "MONTHLY", "legacyFee", "7",
                "charges[0].legacyFee", "8");

        assertThat(AcceptedNames.refused(List.of(new Comparison("contains", null, List.of("legacyFee"), SUPPORTED)),
                body)).containsExactly("legacyFee");
    }

    @Test
    @DisplayName("A set holding one name sent is a value's closed set, not the names the code accepts")
    void refusesNoneForASetHoldingOneNameSent() {
        final Map<String, String> body = Map.of("name", "a3k9", "type", "name");

        assertThat(AcceptedNames.refused(List.of(new Comparison("contains", null, List.of("name"),
                List.of("name", "code"))), body)).isEmpty();
    }

    @Test
    @DisplayName("A set of as many items as the agent shows may be cut short, so it refuses none")
    void refusesNoneForASetThatMayBeCutShort() {
        final List<String> fifty = IntStream.range(0, 48).mapToObj(each -> "field" + each)
                .collect(Collectors.toList());
        fifty.addAll(List.of("name", "frequency"));

        assertThat(AcceptedNames.refused(List.of(new Comparison("contains", null, List.of("name"), fifty)),
                Map.of("name", "a3k9", "frequency", "MONTHLY", "legacyFee", "7"))).isEmpty();
    }

    @Test
    @DisplayName("A list's items are sent under the list's own name")
    void readsAListByItsName() {
        assertThat(AcceptedNames.nameOf("charges[0]")).isEqualTo("charges");
    }

    @Test
    @DisplayName("A comparison with no set refuses none")
    void refusesNoneWithNoSet() {
        assertThat(AcceptedNames.refused(List.of(new Comparison("equals", null, List.of("name"),
                Collections.emptyList())), Map.of("name", "a3k9", "frequency", "MONTHLY"))).isEmpty();
    }
}
