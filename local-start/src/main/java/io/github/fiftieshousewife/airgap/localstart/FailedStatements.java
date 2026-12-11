package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaRound;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.MigrationTools;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

// The statements a stand-in database refused in the last launch, from the agent's record of its SQL: each refused as it
// was sent (rejected, such as SQL H2 can't read), or prepared and then failed when run (failed, such as a value it
// couldn't take), with H2's error. An application may catch the error and carry on, so a start that is ready and
// refused no call may still be answering wrongly; the loop names each, with the code that sent it, when it ends. Some
// are the application's own checks, such as for a table an older version had, refused as they would be on the
// database; a migration tool asking for its own table before making it isn't named (see MigrationTools).
final class FailedStatements {

    private FailedStatements() {
    }

    // Each statement refused when sent, then each that failed when run, each on a line of its own after a line saying
    // so; empty if none was
    static String in(final File report) throws IOException {
        final File record = SchemaRound.recordOf(report);
        if (!record.isFile()) {
            return "";
        }
        final Map<String, StringBuilder> said = lastLaunch(record);
        return heading("\n  These SQL statements H2 rejected when they were sent, with its error code; the"
                + " application may have carried on without them:", said.get("rejected"))
                + heading("\n  These SQL statements failed when run on H2, with its error code; the application"
                + " may have carried on without them:", said.get("failed"));
    }

    // The last launch's refusals and failures in the record, each said under its kind
    private static Map<String, StringBuilder> lastLaunch(final File record) throws IOException {
        final Map<String, Map<?, ?>> statements = new LinkedHashMap<>();
        final Map<String, StringBuilder> said = new LinkedHashMap<>();
        said.put("rejected", new StringBuilder());
        said.put("failed", new StringBuilder());
        for (final String line : Files.readAllLines(record.toPath(), StandardCharsets.UTF_8)) {
            if (SchemaRound.LAUNCH_MARK.equals(line.trim())) {
                said.values().forEach(lines -> lines.setLength(0));
            } else {
                read((Map<?, ?>) JsonText.parse(line), statements, said);
            }
        }
        return said;
    }

    private static String heading(final String heading, final StringBuilder lines) {
        return lines.length() == 0 ? "" : heading + lines;
    }

    // A statement line kept, to name the statements refused later; a refusal or failure said under its kind
    private static void read(final Map<?, ?> line, final Map<String, Map<?, ?>> statements,
            final Map<String, StringBuilder> said) {
        final String id = String.valueOf(line.get("id"));
        final String kindOfLine = String.valueOf(line.get("line"));
        if ("statement".equals(kindOfLine)) {
            statements.put(id, line);
        }
        final StringBuilder kind = said.get(kindOfLine);
        final Map<?, ?> statement = statements.get(id);
        if (kind != null && !isMigrationToolsOwn(line, statement)) {
            kind.append(saying(line, statement));
        }
    }

    private static boolean isMigrationToolsOwn(final Map<?, ?> failed, final Map<?, ?> statement) {
        return statement != null && MigrationTools.isLookingForItsOwnTable(String.valueOf(statement.get("sql")),
                ((Number) failed.get("code")).intValue());
    }

    private static String saying(final Map<?, ?> failed, final Map<?, ?> statement) {
        final int code = ((Number) failed.get("code")).intValue();
        return statement == null ? "\n  " + code + ": statement " + failed.get("id")
                : "\n  " + code + ": " + statement.get("sql") + " (from " + statement.get("caller") + ")";
    }
}
