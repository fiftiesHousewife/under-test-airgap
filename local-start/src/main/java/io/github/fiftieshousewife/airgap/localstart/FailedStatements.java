package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaRound;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

// The statements a stand-in database failed to run in the last start, from the agent's record of its SQL: each
// prepared, then failed when run, with H2's error, such as a value it couldn't take. An application may catch the
// error and carry on, so a start that is ready and refused nothing may still be answering wrongly; the loop names
// each, with the code that sent it, when it ends.
final class FailedStatements {

    private FailedStatements() {
    }

    // Each statement that failed when run, on a line of its own after a line saying so; empty if none did
    static String in(final File report) throws IOException {
        final File record = SchemaRound.recordOf(report);
        if (!record.isFile()) {
            return "";
        }
        final Map<String, Map<?, ?>> statements = new LinkedHashMap<>();
        final StringBuilder text = new StringBuilder();
        for (final String line : Files.readAllLines(record.toPath(), StandardCharsets.UTF_8)) {
            text.append(read((Map<?, ?>) JsonText.parse(line), statements));
        }
        return text.length() == 0 ? "" : "\n  But these statements failed when run on the stand-in, with H2's error;"
                + " the application may have carried on without them:" + text;
    }

    // A statement line kept, to name the statements that fail later; a failure said; nothing for any other line
    private static String read(final Map<?, ?> line, final Map<String, Map<?, ?>> statements) {
        final String id = String.valueOf(line.get("id"));
        if ("statement".equals(line.get("line"))) {
            statements.put(id, line);
        }
        return "failed".equals(line.get("line")) ? saying(line, statements.get(id)) : "";
    }

    private static String saying(final Map<?, ?> failed, final Map<?, ?> statement) {
        final int code = ((Number) failed.get("code")).intValue();
        return statement == null ? "\n  " + code + ": statement " + failed.get("id")
                : "\n  " + code + ": " + statement.get("sql") + " (from " + statement.get("caller") + ")";
    }
}
