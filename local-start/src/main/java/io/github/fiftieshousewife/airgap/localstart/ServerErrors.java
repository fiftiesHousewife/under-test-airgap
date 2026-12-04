package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.explore.Explorer;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

// The routes the explorer's requests were answered with a server error (5xx) for in the last start, from its log's last
// summary, each with why: the stand-in's fault, named among the statements it refused or failed; the application's
// own, not handling a value the explorer changed; or a row it needs missing, or a field needing a value the settings
// can give. A page that fails is one whose SQL the start never sends, so the loop names each when it ends.
final class ServerErrors {

    private ServerErrors() {
    }

    // Each, on a line of its own after a line saying so; empty if none was, or the start wasn't explored
    static String in(final File report) throws IOException {
        final File log = new File(report.getAbsoluteFile().getParentFile(), Explorer.LOG);
        if (!log.isFile()) {
            return "";
        }
        List<?> errors = null;
        for (final String line : Files.readAllLines(log.toPath(), StandardCharsets.UTF_8)) {
            final Object summary = ((Map<?, ?>) JsonText.parse(line)).get("summary");
            errors = summary == null ? errors : (List<?>) ((Map<?, ?>) summary).get("server_errors");
        }
        if (errors == null || errors.isEmpty()) {
            return "";
        }
        final StringBuilder said = new StringBuilder("\n  The explorer's requests to these were answered with a server"
                + " error (5xx), each with why, from the first time:");
        errors.forEach(error -> said.append("\n  ").append(error));
        return said.toString();
    }
}
