package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import org.junit.jupiter.api.Test;

// A parameter's markers follow its type, never its name, and are its own for the run
class UniqueValueMarkersTest {

    @Test
    void givesEachTypeItsKindOfMarker() {
        final UniqueValueMarkers markers = new UniqueValueMarkers();
        assertAll(
                () -> assertThat(markers.forField("a", "integer", "")).containsExactly("1000003"),
                () -> assertThat(markers.forField("b", "date", "")).containsExactly("2021-02-13"),
                () -> assertThat(markers.forField("c", "email", "")).containsExactly("ag1000@example.invalid"),
                () -> assertThat(markers.forField("d", "boolean", "")).isEmpty(),
                () -> assertThat(markers.forField("e", "hidden", "")).isEmpty());
    }

    @Test
    void writesADateAsTheParametersExampleIsAndTriesItFirst() {
        assertThat(new UniqueValueMarkers().forField("submittedOn", "string", "28 June 2022"))
                .startsWith("13 February 2021");
    }

    @Test
    void givesAParameterOfNoKnownTypeEachKind() {
        final List<String> markers = new UniqueValueMarkers().forField("name", "", "");
        assertAll(
                () -> assertThat(markers).containsExactly("ag1000", "1000003", "2021-02-13", "ag1001@example.invalid"),
                () -> assertThat(markers).allMatch(UniqueValueMarkers::isMarker));
    }

    @Test
    void keepsAParametersMarkersForTheRunAndGivesAnotherItsOwn() {
        final UniqueValueMarkers markers = new UniqueValueMarkers();
        final List<String> first = markers.forField("POST /clients officeId", "integer", "");
        assertAll(
                () -> assertThat(markers.forField("POST /clients officeId", "integer", "")).isEqualTo(first),
                () -> assertThat(markers.forField("POST /loans officeId", "integer", "")).doesNotContainAnyElementsOf(
                        first));
    }
}
