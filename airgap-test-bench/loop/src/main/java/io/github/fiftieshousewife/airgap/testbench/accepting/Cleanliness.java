package io.github.fiftieshousewife.airgap.testbench.accepting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.files.TextFiles;
import io.github.fiftieshousewife.airgap.testbench.schemas.SchemaRound;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// H2's codes for a statement a schema could make fail: a table or column missing, a value of the wrong type.
final class Cleanliness {

    private static final Set<Integer> SCHEMA_FAULTS = new HashSet<>(Arrays.asList(42_102, 42_103, 42_104, 42_122,
            90_015, 22_018, 22_001));

    private final File folder;

    Cleanliness(final File folder) {
        this.folder = folder;
    }

    // Why it isn't clean; null when it is
    String faultOf(final Built built) throws IOException {
        return BuiltThings.SCHEMA.equals(built.getWhat()) ? schemaFault(built.getSystem())
                : answersFault(built.getSystem());
    }

    private String schemaFault(final String system) throws IOException {
        final Map<?, ?> verdict = Values.map(Values.map(Values.object(JsonText.parse(TextFiles.readOr(
                new File(folder, "h2-compatibility.json"), "{}")), "h2-compatibility.json"), "systems"), system);
        final int judged = Values.number(verdict, "judged", 0);
        final int passed = Values.number(verdict, "compiled", 0) + Values.number(verdict, "skipped", 0);
        if (judged == 0 || passed < judged) {
            return (judged - passed) + " of " + judged + " statements don't compile in H2 with it";
        }
        final long faults = lines("calls-sql.jsonl").stream().filter(line -> isSchemaFault(line)).count();
        return faults == 0 ? null : faults + " statements failed on the stand-in for a missing table or column, or a"
                + " value's type";
    }

    private static boolean isSchemaFault(final Map<?, ?> line) {
        final String kind = Values.text(line, "line", "");
        return ("rejected".equals(kind) || "failed".equals(kind))
                && SCHEMA_FAULTS.contains(Values.number(line, "code", 0));
    }

    private String answersFault(final String system) throws IOException {
        final long defaulted = lines("stand-in-exchanges.jsonl").stream().filter(line -> system.equals(
                Values.text(line, "system", "")) && "default".equals(Values.text(line, "answered_by", ""))).count();
        return defaulted == 0 ? null : defaulted + " requests got the default empty response";
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "One of the loop's own files, by a fixed name")
    // The lines since the last launch began, if the file marks launches; else all of them
    private List<Map<?, ?>> lines(final String name) throws IOException {
        final List<Map<?, ?>> lines = new ArrayList<>();
        for (final String line : TextFiles.readOr(new File(folder, name), "").split("\n")) {
            if (SchemaRound.LAUNCH_MARK.equals(line.trim())) {
                lines.clear();
            } else if (!line.trim().isEmpty()) {
                lines.add(Values.object(JsonText.parse(line), name));
            }
        }
        return lines;
    }
}
