package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

// A correction holds only for the operation whose response made it; a try that changed one field from its best blames
// only that field; and a value the explore settings give a field is never struck off it
class CorrectionScopeTest {

    @Test
    void holdsACorrectionForItsOperationBlamesTheFieldATryChangedAndKeepsTheSettingsValues() throws IOException {
        final Route transfers = route("/accounttransfers");
        transfers.addField("transferDate", "");
        transfers.addField("dateFormat", "");
        final Route other = route("/loans");
        final Corrections corrections = new Corrections(Collections.singletonMap("transferDate", "01 January 2024"));
        corrections.newIn(transfers, invalidDate(transfers), Collections.singletonMap("transferDate", "2000-01-01"));
        corrections.newIn(transfers, invalidDate(transfers), Collections.singletonMap("transferDate",
                "01 January 2024"));
        transfers.tried(0, 400);
        transfers.tried(0, 400);
        corrections.newIn(transfers, invalidDate(transfers), Collections.singletonMap("transferDate", "airgap"));
        assertAll(
                () -> assertThat(corrections.valid(transfers, "transferDate", Arrays.asList("2000-01-01",
                        "01 January 2024", "airgap"))).containsExactly("01 January 2024", "airgap"),
                () -> assertThat(corrections.valid(other, "transferDate", Collections.singletonList("2000-01-01")))
                        .containsExactly("2000-01-01"));
    }

    private static Page invalidDate(final Route route) {
        return new Page(route.getUrl(), 400, "{\"errors\": [{\"parameterName\": \"transferDate\","
                + " \"developerMessage\": \"The parameter transferDate has value: x which is invalid date\"}]}");
    }

    private static Route route(final String path) throws IOException {
        return Requests.of(ApiDocument.operations("{\"openapi\": \"3.0.3\", \"paths\": {\"" + path + "\":"
                + " {\"post\": {}}}}", Urls.of("http://localhost:8080/")).get(0), Collections.emptySet());
    }
}
