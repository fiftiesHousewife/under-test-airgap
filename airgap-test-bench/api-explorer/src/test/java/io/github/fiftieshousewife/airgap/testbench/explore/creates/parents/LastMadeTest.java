package io.github.fiftieshousewife.airgap.testbench.explore.creates.parents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.AbstractMap;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LastMadeTest {

    private static final String LOANS = "POST /loans";
    private static final Map<String, String> BODY = Collections.singletonMap("clientId", "1");

    @Test
    void keepsACreatesLast2xxRequestWithoutTheIdItWasSentWith() throws MalformedURLException {
        final Map<String, String> headers = new LinkedHashMap<>();
        headers.put(ServerFaults.ID_HEADER, "7");
        headers.put("Accept", "application/json");
        final LastMade made = new LastMade();
        made.sent(LOANS, 200, new AbstractMap.SimpleImmutableEntry<>(BODY, Sent.builder().method("POST")
                .url(URI.create("http://127.0.0.1:1/loans").toURL()).headers(headers).body("{}").build()));
        assertAll(
                () -> assertThat(made.request("POST /clients")).isEmpty(),
                () -> assertThat(made.request(LOANS).map(Map.Entry::getKey)).contains(BODY),
                () -> assertThat(made.request(LOANS).map(each -> each.getValue().getHeaders()))
                        .contains(Collections.singletonMap("Accept", "application/json")));
    }

    // A charge made under loan 4 is changed under loan 4, whatever loan the other routes are sent
    @Test
    void givesARowMadeUnderAParentTheParentItsRequestSent() throws MalformedURLException {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("loanId", "4");
        sent.put("amount", "10");
        final LastMade made = new LastMade();
        made.sent("POST /loans/{loanId}/charges", 200, new AbstractMap.SimpleImmutableEntry<>(sent, Sent.builder()
                .method("POST").url(URI.create("http://127.0.0.1:1/loans/4/charges").toURL())
                .headers(Collections.emptyMap()).body("{}").build()));
        final Map<String, String> row = new LinkedHashMap<>();
        row.put("loanId", "4");
        row.put("chargeId", "9");
        assertAll(
                () -> assertThat(made.rowOf("POST /loans/{loanId}/charges", "chargeId", Optional.of("9")))
                        .isEqualTo(row),
                () -> assertThat(made.rowOf("POST /loans/{loanId}/charges", "chargeId", Optional.empty())).isEmpty());
    }
}
