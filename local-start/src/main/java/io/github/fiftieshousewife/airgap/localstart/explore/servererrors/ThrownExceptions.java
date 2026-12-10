package io.github.fiftieshousewife.airgap.localstart.explore.servererrors;

import io.github.fiftieshousewife.airgap.localstart.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.shared.ReportFiles;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The first exception the agent kept for each request the explorer sent, from <report>-requests.jsonl, read as it
// grows: shown as its class and message, its deepest cause, and the frame that cause was made in
final class ThrownExceptions {

    static final String FILE = ReportFiles.REPORT.replace(".jsonl", "-requests.jsonl");

    private final GrowingFile requests;
    private final Map<String, String> byId = new HashMap<>();

    ThrownExceptions(final File folder) throws IOException {
        this.requests = new GrowingFile(new File(folder, FILE));
        requests.gained();
    }

    Optional<String> of(final String id) throws IOException {
        for (final String line : requests.gained().split("\n")) {
            if (!line.trim().isEmpty()) {
                final Map<?, ?> thrown = (Map<?, ?>) JsonText.parse(line);
                byId.putIfAbsent(String.valueOf(thrown.get("id")), shown(thrown));
            }
        }
        return Optional.ofNullable(byId.remove(id));
    }

    private static String shown(final Map<?, ?> thrown) {
        final List<?> causes = (List<?>) thrown.get("causes");
        final String deepest = causes == null || causes.isEmpty() ? "" : ", caused by " + causes.get(causes.size() - 1);
        return thrown.get("class") + ": " + thrown.get("message") + deepest + " at " + thrown.get("at");
    }
}
