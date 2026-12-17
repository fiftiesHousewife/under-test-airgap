package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

// Which field a comparison was of: the one field sent a value the comparison holds; else, when two fields were sent
// it, the field its getter names; and, as fields are kept by the last part of their names, two nested fields with the
// same last part are one
class ComparedFieldTest {

    private static Comparison equalsOf(final String read, final String value) {
        return new Comparison("equals", read, Arrays.asList(value, "wanted"), Collections.emptyList(), Outcome.NONE);
    }

    @Test
    void findsTheOneFieldSentTheValue() {
        final Map<String, String> body = Map.of("code", "m-1", "name", "m-2");
        assertThat(ComparedValues.of(List.of(equalsOf(null, "m-2")), body, Set.of("code", "name")))
                .containsExactly(Map.entry("name", List.of("wanted")));
    }

    @Test
    void findsAFieldByItsGetterWhenTwoFieldsWereSentTheValue() {
        final Map<String, String> body = Map.of("code", "1", "rank", "1");
        assertThat(ComparedValues.of(List.of(equalsOf("getRank", "1")), body, Set.of("code", "rank")))
                .containsExactly(Map.entry("rank", List.of("wanted")));
    }

    @Test
    void findsNoFieldWhenTheValueIsSharedAndNoGetterNamesOne() {
        final Map<String, String> body = Map.of("code", "1", "rank", "1");
        assertThat(ComparedValues.of(List.of(equalsOf("lookup", "1")), body, Set.of("code", "rank"))).isEmpty();
    }

    @Test
    void keepsTwoNestedFieldsWithTheSameLastPartAsOne() {
        final Map<String, String> body = new LinkedHashMap<>();
        body.put("loan.type", "m-1");
        body.put("charge.type", "m-2");
        assertThat(ComparedValues.of(List.of(equalsOf(null, "m-1"), new Comparison("equals", null,
                Arrays.asList("m-2", "fee"), Collections.emptyList(), Outcome.NONE)), body, Set.of("type")))
                .containsExactly(Map.entry("type", List.of("wanted", "fee")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"_persistence_get_fromPeriod", "$$_hibernate_read_fromPeriod"})
    @DisplayName("A getter a persistence library wove into an entity names the property it reads")
    void findsAFieldByAGetterAPersistenceLibraryWove(final String read) {
        final Map<String, String> body = Map.of("charts.chartSlabs.fromPeriod", "90",
                "charts.chartSlabs.toPeriod", "90");
        assertThat(ComparedValues.of(List.of(equalsOf(read, "90")), body, Set.of("fromPeriod", "toPeriod")))
                .containsExactly(Map.entry("fromPeriod", List.of("wanted")));
    }
}
