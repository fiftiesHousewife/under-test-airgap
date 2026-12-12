package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// Each test is described by what it does, what it sent that tells it apart, and how it went
class DescriptionTest {

    private static final String CLOSURES = "/api/glclosures";
    private static final String ONE_CLOSURE = "/api/glclosures/{glClosureId}";

    private static Map<?, ?> behaviour(final String json) {
        return (Map<?, ?>) JsonText.parse(json);
    }

    private static String creating(final String more) {
        return Description.displayed(behaviour("{\"method\":\"POST\",\"address\":\"" + CLOSURES + "\","
                + "\"operation\":\"Create an Accounting Closure\"," + more + "}"), Optional.of(reference()), CLOSURES);
    }

    private static Map<String, String> reference() {
        final Map<String, String> values = new HashMap<>();
        values.put("comments", "Closed");
        values.put("closingDate", "2024-01-31");
        return values;
    }

    @Test
    void describesWhatEachTestDoesWhatTellsItApartAndHowItWent() {
        assertAll(
                () -> assertThat(creating("\"status\":200,\"values\":{\"comments\":\"Closed\"}"))
                        .isEqualTo("creating an accounting closure succeeds"),
                () -> assertThat(creating("\"status\":201,\"values\":{\"comments\":\"airgap\",\"closingDate\":"
                        + "\"2000-01-01\"}")).isEqualTo("creating an accounting closure with comments \"airgap\" and"
                        + " closing date 2000-01-01 succeeds"),
                () -> assertThat(creating("\"status\":200,\"values\":{\"comments\":\"\"}"))
                        .isEqualTo("creating an accounting closure with an empty comments succeeds"),
                () -> assertThat(creating("\"status\":302")).isEqualTo("creating an accounting closure redirects"));
    }

    @Test
    void namesTheMethodInCamelCaseWithoutTheValuesOrThePathsOwnField() {
        assertThat(Description.named(behaviour("{\"method\":\"GET\",\"address\":\"" + ONE_CLOSURE + "\",\"status\""
                + ":200,\"values\":{\"glClosureId\":\"7\"}}"), Optional.of(Collections.singletonMap("glClosureId",
                "4")), ONE_CLOSURE))
                .isEqualTo("gettingApiGlclosuresByGlClosureIdSucceeds");
    }

    // A success described by the rows it wrote and the tables it wrote them to, never by a marker the explorer made up
    @Test
    void describesASuccessByTheRowsItWroteAndTheTablesItWroteThemTo() {
        final String labels = "/labels/{id}";
        assertAll(
                () -> assertThat(Description.displayed(behaviour("{\"method\":\"PUT\",\"status\":200,"
                        + "\"values\":{\"label\":\"agzr5q\"},\"statements\":[\"update label set label = ? where id"
                        + " = ?\"]}"), Optional.of(Collections.singletonMap("label", "x")), labels))
                        .isEqualTo("putting labels by id updates a row in the label table"),
                () -> assertThat(Description.displayed(behaviour("{\"method\":\"PUT\",\"status\":200,"
                        + "\"statements\":[\"select id from label where id = ?\"]}"), Optional.empty(), labels))
                        .isEqualTo("putting labels by id writes no row"),
                () -> assertThat(Description.displayed(behaviour("{\"method\":\"DELETE\",\"status\":204,"
                        + "\"statements\":[\"delete from rel_operation__label where label_id = ?\",\"delete from"
                        + " public.label where id = ?\"]}"), Optional.empty(), labels))
                        .isEqualTo("deleting labels by id deletes a row from the rel operation label and label tables"),
                () -> assertThat(Description.displayed(behaviour("{\"method\":\"PUT\",\"status\":302,"
                        + "\"values\":{\"label\":\"agzr5q\"}}"), Optional.of(Collections.singletonMap("label", "x")),
                        labels)).isEqualTo("putting labels by id redirects"));
    }

    // The row's id, which the path names and the body may send again, tells a reader nothing "by id" doesn't
    @Test
    void leavesOutAFieldThePathNamesOrAValueThePathHolds() {
        assertThat(Description.displayed(behaviour("{\"method\":\"PUT\",\"address\":\"/api/labels/{labelId}\","
                + "\"status\":200,\"values\":{\"labelId\":\"1105\",\"id\":\"1105\",\"name\":\"Bills\"},"
                + "\"statements\":[\"update label set label = ? where id = ?\"]}"), Optional.of(
                Collections.singletonMap("name", "Rent")), "/labels/{id}"))
                .isEqualTo("putting labels by id with name \"Bills\" updates a row in the label table");
    }
}
