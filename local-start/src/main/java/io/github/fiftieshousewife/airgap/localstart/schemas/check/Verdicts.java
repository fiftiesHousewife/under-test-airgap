package io.github.fiftieshousewife.airgap.localstart.schemas.check;

import io.github.fiftieshousewife.airgap.localstart.json.JsonWriting;
import io.github.fiftieshousewife.airgap.localstart.schemas.Recorded;
import io.github.fiftieshousewife.airgap.localstart.schemas.RecordedStatement;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The verdict of each database's statement check, as the decision that H2 stands in only where every statement
 * compiles asks: {@code h2-compatibility.json} beside the profile, so a reviewer can see what it rests on: H2's
 * version, and for each system, the schema it was checked against, how many statements were judged and how many
 * compiled, and each statement, the code that sent it, and whether it compiled, with H2's code and message if not.
 */
public final class Verdicts {

    /** The verdicts' file's name, beside the profile. */
    public static final String FILE = "h2-compatibility.json";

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
        verdict.put("compiled", statements.size() - checked.getRejected().size());
        verdict.put("statements", statements);
        systems.put(system, verdict);
        final Map<String, Object> all = new LinkedHashMap<>();
        all.put("h2", h2);
        all.put("systems", systems);
        Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
        Files.write(file.toPath(), JsonWriting.of(all).getBytes(StandardCharsets.UTF_8));
    }

    private static Map<String, Object> statement(final String id, final Checked checked,
            final RecordedStatement recorded) {
        final Map<String, Object> statement = new LinkedHashMap<>();
        statement.put("id", id);
        statement.put("sql", recorded == null ? "" : recorded.getSql());
        statement.put("caller", recorded == null ? "(unknown)" : recorded.getCaller());
        statement.put("compiled", checked.codeOf(id) == 0);
        if (checked.codeOf(id) != 0) {
            statement.put("code", checked.codeOf(id));
            statement.put("message", checked.messageOf(id));
        }
        return statement;
    }
}
