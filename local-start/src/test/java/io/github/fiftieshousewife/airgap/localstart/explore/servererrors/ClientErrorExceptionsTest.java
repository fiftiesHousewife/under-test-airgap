package io.github.fiftieshousewife.airgap.localstart.explore.servererrors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Requests;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A 4xx whose request met an exception the agent kept, as a body the application's JSON reader couldn't read: the
// page shows the exception and the request's id, for the explore log, and is read as it was, with no cause sorted
class ClientErrorExceptionsTest {

    private static final String DOCUMENT = "{\"openapi\": \"3.0.1\", \"paths\": {\"/centers\": {\"post\":"
            + " {\"requestBody\": {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\","
            + " \"properties\": {\"groupMembers\": {\"type\": \"string\"}}}}}}}}}}";

    @Test
    void showsTheExceptionA4xxsRequestMetWithItsIdAndReadsThePageAsItWas(@TempDir final Path folder)
            throws IOException {
        final ServerFaults faults = new ServerFaults(folder.toFile());
        final Route route = Requests.of(ApiDocument.operations(DOCUMENT, Urls.of("http://localhost:8080/")).get(0),
                Collections.emptySet());
        final Map<String, Object> thrown = new LinkedHashMap<>();
        thrown.put("class", "org.example.InvalidJsonException");
        thrown.put("message", "Cannot deserialize value of type `java.lang.Long` from String \"aglhkv\"");
        thrown.put("at", "org.example.Centers.create:40");
        thrown.put("id", faults.nextId());
        Files.write(folder.resolve(ThrownExceptions.FILE), List.of(JsonWriting.of(thrown)), StandardCharsets.UTF_8);
        final URL url = Urls.of("http://localhost:8080/centers");

        final Page page = faults.read(new Page(url, 400, "{}"), route, Map.of("groupMembers[0]", "aglhkv"));

        assertAll(
                () -> assertThat(page.getThrown()).contains("from String \"aglhkv\""),
                () -> assertThat(page.getErrors()).isEmpty(),
                () -> assertThat(page.shown()).containsEntry("request_id", "1"));
    }
}
