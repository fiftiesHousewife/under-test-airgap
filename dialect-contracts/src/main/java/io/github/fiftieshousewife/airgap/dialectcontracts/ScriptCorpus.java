package io.github.fiftieshousewife.airgap.dialectcontracts;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import lombok.Getter;

/**
 * A schema script a library publishes for a database, read from its jar on the class path: its statements end with
 * {@code ;}, and lines begun {@code --} are comments. Each statement is a change of its own, named by its place.
 */
@Getter
@SuppressFBWarnings(value = {"SQL_INJECTION_JDBC", "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE",
    "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION"},
        justification = "A schema script a library publishes, run on purpose, in a test; it throws what its database"
                + " throws")
public final class ScriptCorpus implements Corpus {

    private final String name;
    private final String resource;

    /**
     * @param name its name
     * @param resource the script's path in its jar
     */
    public ScriptCorpus(final String name, final String resource) {
        this.name = name;
        this.resource = resource;
    }

    @Override
    public File getRules() {
        return null;
    }

    @Override
    public List<String> replay(final Connection connection, final Ledger ledger) throws Exception {
        final List<String> changes = new ArrayList<>();
        final List<String> statements = statements();
        try (Statement statement = connection.createStatement()) {
            for (int each = 0; each < statements.size(); each++) {
                final String change = resource + "::" + (each + 1);
                ledger.starts(change);
                statement.execute(statements.get(each));
                changes.add(change + " EXECUTED");
            }
        }
        return changes;
    }

    List<String> statements() throws IOException {
        final String text;
        try (InputStream in = ScriptCorpus.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("no script on the class path at " + resource);
            }
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        final String code = Arrays.stream(text.split("\r?\n")).filter(line -> !line.trim().startsWith("--"))
                .collect(Collectors.joining("\n"));
        return Arrays.stream(code.split(";")).map(String::trim).filter(sql -> !sql.isEmpty())
                .collect(Collectors.toList());
    }
}
