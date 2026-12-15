package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;

// Each request a POST endpoint's run sent, with its status, written to tries.jsonl in the endpoint's folder as it is
// sent (see schema/airgap-endpoint-tries.schema.json). The headers are left out, as they hold the login.
final class TriesFile implements CreatesRun.Sender {

    static final String SCHEMA = "https://raw.githubusercontent.com/fiftiesHousewife/under-test-airgap/main/schema/"
            + "airgap-endpoint-tries.schema.json";

    private final CreatesRun.Sender sender;
    private final File file;
    private int sent;

    TriesFile(final CreatesRun.Sender sender, final File file) {
        this.sender = sender;
        this.file = file;
    }

    @Override
    public TrySent send(final String route, final Map<String, String> body, final Sent request) throws IOException {
        final TrySent response = sender.send(route, body, request);
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("$schema", SCHEMA);
        line.put("route", route);
        line.put("method", request.getMethod());
        line.put("url", String.valueOf(request.getUrl()));
        line.put("body", request.getBody());
        line.put("status", response.getStatus());
        Files.write(file.toPath(), (JsonWriting.of(line) + "\n").getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        sent++;
        return response;
    }

    int count() {
        return sent;
    }
}
