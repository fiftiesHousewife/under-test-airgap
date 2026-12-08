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
    void namesTheMethodInCamelCaseWithoutTheValues() {
        assertThat(Description.named(behaviour("{\"method\":\"GET\",\"address\":\"" + ONE_CLOSURE + "\",\"status\""
                + ":200,\"values\":{\"glClosureId\":\"7\"}}"), Optional.of(Collections.singletonMap("glClosureId",
                "4")), ONE_CLOSURE))
                .isEqualTo("gettingApiGlclosuresByGlClosureIdWithGlClosureIdSucceeds");
    }
}
