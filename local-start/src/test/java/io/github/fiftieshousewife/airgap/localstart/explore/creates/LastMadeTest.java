package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.AbstractMap;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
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
        made.succeeded(LOANS, new AbstractMap.SimpleImmutableEntry<>(BODY, Sent.builder().method("POST")
                .url(URI.create("http://127.0.0.1:1/loans").toURL()).headers(headers).body("{}").build()));
        assertAll(
                () -> assertThat(made.request("POST /clients")).isEmpty(),
                () -> assertThat(made.request(LOANS).map(Map.Entry::getKey)).contains(BODY),
                () -> assertThat(made.request(LOANS).map(each -> each.getValue().getHeaders()))
                        .contains(Collections.singletonMap("Accept", "application/json")));
    }
}
