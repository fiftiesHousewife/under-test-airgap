package io.github.fiftieshousewife.airgap.localstart.schemas.check;

import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.RecordedStatement;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The verdict of each database's statement check, as the decision that H2 stands in only where every statement
 * compiles asks: {@code h2-compatibility.json} beside the profile, so a reviewer can see what it rests on: H2's
 * version, and for each system, the schema it was checked against, how many statements were judged, how many
 * compiled, how many the stand-in skipped and how many a stub answered, and each statement, the code that sent it, and
 * its verdict: compiled, skipped (with why) or stubbed (with the procedure: H2 never judged either, so neither counts
 * as compiling), or rejected (with H2's code and message).
 * {@code FILE} is its name.
 */
public final class Verdicts {

    public static final String FILE = "h2-compatibility.json";

    private static final Map<String, String> DETAILS = new HashMap<>();

    static {
        DETAILS.put("skipped", "why");
        DETAILS.put("stubbed", "procedure");
        DETAILS.put("rejected", "message");
    }

    private final File file;
    private final Map<String, Object> systems = new TreeMap<>();
    private String h2 = "";

    /** @param folder the loop's folder, beside the profile */
    public Verdicts(final File folder) {
        this.file = new File(folder, FILE);
    }

    /**
     * @param system the system's id
     * @param checked what its check said
     * @param recorded the statements checked
     * @throws IOException if the verdicts can't be written
     */
    public void add(final String system, final Checked checked, final Recorded recorded) throws IOException {
        h2 = checked.getH2();
        final List<Object> statements = new ArrayList<>();
        checked.getIds().forEach(id -> statements.add(statement(id, checked, recorded.getStatements().get(id))));
        final Map<String, Object> verdict = new LinkedHashMap<>();
        verdict.put("schema", checked.getSchema().getAbsolutePath());
        verdict.put("judged", statements.size());
        verdict.put("compiled", statements.size() - checked.getRejected().size() - checked.getSkipped().size()
                - checked.getStubbed().size());
        verdict.put("skipped", checked.getSkipped().size());
        verdict.put("stubbed", checked.getStubbed().size());
        verdict.put("statements", statements);
        systems.put(system, verdict);
        final Map<String, Object> all = new LinkedHashMap<>();
        all.put("h2", h2);
        all.put("systems", systems);
        TextFiles.write(file, JsonWriting.of(all));
    }

    private static Map<String, Object> statement(final String id, final Checked checked,
            final RecordedStatement recorded) {
        final Map<String, Object> statement = new LinkedHashMap<>();
        statement.put("id", id);
        statement.put("sql", recorded == null ? "" : recorded.getSql());
        statement.put("caller", recorded == null ? "(unknown)" : recorded.getCaller());
        final String verdict = verdictOf(checked, id);
        statement.put("compiled", "compiled".equals(verdict));
        statement.put("verdict", verdict);
        if ("rejected".equals(verdict)) {
            statement.put("code", checked.codeOf(id));
        }
        if (!"compiled".equals(verdict)) {
            statement.put(DETAILS.get(verdict), checked.messageOf(id));
        }
        return statement;
    }

    // Compiled, skipped or stubbed (H2 never judged it), or rejected
    private static String verdictOf(final Checked checked, final String id) {
        final boolean skipped = checked.isSkipped(id);
        if (skipped || checked.isStubbed(id)) {
            return skipped ? "skipped" : "stubbed";
        }
        return checked.codeOf(id) == 0 ? "compiled" : "rejected";
    }
}
