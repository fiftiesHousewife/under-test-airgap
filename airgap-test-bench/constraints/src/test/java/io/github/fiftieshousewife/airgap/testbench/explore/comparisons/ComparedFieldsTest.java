package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("A comparison is the field's sent a value only it was sent, else the field its getter names, and gives"
        + " the values its kind shows")
class ComparedFieldsTest {

    @Test
    @DisplayName("The one field sent a value the comparison holds is the comparison's")
    void findsTheOneFieldSentTheValue() {
        assertThat(ComparedPaths.byKeyword(List.of(equalsOf(null, "m-2")), Map.of("code", "m-1", "name", "m-2")))
                .isEqualTo(Map.of("name", Map.of("examples", List.of("wanted"))));
    }

    @Test
    @DisplayName("Where two fields were sent the value, the field the getter names is the comparison's")
    void findsAFieldByItsGetterWhenTwoFieldsWereSentTheValue() {
        assertThat(ComparedPaths.byKeyword(List.of(equalsOf("getRank", "1")), Map.of("code", "1", "rank", "1")))
                .isEqualTo(Map.of("rank", Map.of("examples", List.of("wanted"))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"_persistence_get_fromPeriod", "$$_hibernate_read_fromPeriod"})
    @DisplayName("A getter a persistence library wove into an entity names the property it reads")
    void findsAFieldByAGetterAPersistenceLibraryWove(final String read) {
        assertThat(ComparedPaths.byKeyword(List.of(equalsOf(read, "90")),
                Map.of("charts.chartSlabs.fromPeriod", "90", "charts.chartSlabs.toPeriod", "90")))
                .isEqualTo(Map.of("charts.chartSlabs.fromPeriod", Map.of("examples", List.of("wanted"))));
    }

    @Test
    @DisplayName("An enum's constants, an array's places, a boolean's values close the set; a size gives none")
    void givesTheClosedSetEachKindShows() {
        final Map<String, String> body = new LinkedHashMap<>();
        body.put("active", "false");
        body.put("entityId", "8803199");
        body.put("type", "AB12");
        assertThat(ComparedPaths.byKeyword(Arrays.asList(
                new Comparison("branch", "isActive", List.of("false"), Collections.emptyList(), Outcome.NONE),
                new Comparison("index", "values", List.of("8803199", "2"), Collections.emptyList(), Outcome.NONE),
                new Comparison("valueOf", null, Arrays.asList(null, "AB12"), List.of("LOAN", "CLIENT"), Outcome.NONE),
                new Comparison("ints", "size", List.of("1", "12"), Collections.emptyList(), Outcome.NONE)), body))
                .isEqualTo(Map.of("active", Map.of("enum", List.of("true", "false")),
                        "entityId", Map.of("enum", List.of("0", "1")),
                        "type", Map.of("enum", List.of("LOAN", "CLIENT"))));
    }

    private static Comparison equalsOf(final String read, final String value) {
        return new Comparison("equals", read, Arrays.asList(value, "wanted"), Collections.emptyList(), Outcome.NONE);
    }
}
