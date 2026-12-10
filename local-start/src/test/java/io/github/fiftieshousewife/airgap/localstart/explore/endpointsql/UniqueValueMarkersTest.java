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
                () -> assertThat(markers.forField("a", "integer", "").get(0)).matches("\\d{7}"),
                () -> assertThat(markers.forField("b", "date", "").get(0)).matches("20[23]\\d-\\d\\d-\\d\\d"),
                () -> assertThat(markers.forField("u", "uuid", "")).singleElement().asString()
                        .matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}"),
                () -> assertThat(markers.forField("t", "date-time", "")).singleElement().asString()
                        .matches("20[23]\\d-\\d\\d-\\d\\dT00:00:00Z"),
                () -> assertThat(markers.forField("c", "email", "").get(0)).matches("ag[0-9a-z]{4}@example\\.invalid"),
                () -> assertThat(markers.forField("d", "boolean", "")).isEmpty(),
                () -> assertThat(markers.forField("e", "hidden", "")).isEmpty());
    }

    @Test
    void writesADateAsTheParametersExampleIsAndTriesItFirst() {
        assertThat(new UniqueValueMarkers().forField("submittedOn", "string", "28 June 2022").get(0))
                .matches("\\d{1,2} [A-Z][a-z]+ 20[23]\\d");
    }

    @Test
    void givesAParameterOfNoKnownTypeEachKind() {
        final List<String> markers = new UniqueValueMarkers().forField("name", "", "");
        assertAll(
                () -> assertThat(markers).hasSize(4).doesNotHaveDuplicates(),
                () -> assertThat(markers.get(0)).matches("ag[0-9a-z]{4}"),
                () -> assertThat(markers).allMatch(UniqueValueMarkers::isMarker),
                () -> assertThat(UniqueValueMarkers.isMarker(null)).as("a value bound as null").isFalse());
    }

    @Test
    void sendsAParameterTheSameMarkersInEveryRunWhateverOrderParametersComeIn() {
        final UniqueValueMarkers first = new UniqueValueMarkers();
        first.forField("GET /offices officeId", "integer", "");
        final UniqueValueMarkers second = new UniqueValueMarkers();
        assertThat(second.forField("POST /clients officeId", "integer", ""))
                .isEqualTo(first.forField("POST /clients officeId", "integer", ""));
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
