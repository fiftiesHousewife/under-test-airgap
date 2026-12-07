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
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.Getter;

/**
 * A schema script a library publishes for a database, read from its jar on the class path: its statements end with
 * {@code ;}, or a line holding only {@code GO} as SQL Server's tools write them, and lines begun {@code --} are
 * comments, as is anything between {@code /*} and {@code *}{@code /}. Each statement is a change of its own, named by
 * its place. The
 * deletes and drops a script may begin with, clearing an earlier install, are left out, as on a new database.
 */
@Getter
@SuppressFBWarnings(value = {"SQL_INJECTION_JDBC", "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE",
    "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION"},
        justification = "A schema script a library publishes, run on purpose, in a test; it throws what its database"
                + " throws")
public final class ScriptCorpus implements Corpus {

    private static final Pattern LINES = Pattern.compile("\r?\n");
    private static final Pattern CLEAN_UP = Pattern.compile(
            "(?is)^(?:DELETE\\s+FROM|DROP\\s+(?:TABLE|INDEX|SEQUENCE)\\s+(?!IF\\s+EXISTS\\b)|USE\\s"
            + "|ALTER\\s+TABLE\\s+\\S+\\s+DROP\\s+CONSTRAINT\\b"
            + "|IF\\s+(?:EXISTS\\s*\\(.*\\)|OBJECT_ID\\s*\\(.*\\)\\s+IS\\s+NOT\\s+NULL)\\s*"
            + "(?:ALTER\\s+TABLE\\s+\\S+\\s+)?(?:DROP|DELETE)\\b)");

    private static final Pattern BLOCK_COMMENT = Pattern.compile("(?s)/\\*.*?\\*/");
    private static final Pattern ENDS = Pattern.compile("(?im);|^\\s*GO\\s*$");

    private final String name;
    private final String resource;
    private final String dialect;

    /**
     * @param name names its test and the folder its approved files are in
     * @param resource the script's path in its jar, written for Postgres
     */
    public ScriptCorpus(final String name, final String resource) {
        this(name, resource, "postgresql");
    }

    /**
     * @param name names its test and the folder its approved files are in
     * @param resource the script's path in its jar
     * @param dialect the dialect it is written in
     */
    public ScriptCorpus(final String name, final String resource, final String dialect) {
        this.name = name;
        this.resource = resource;
        this.dialect = dialect;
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
        final String code = BLOCK_COMMENT.matcher(Arrays.stream(LINES.split(text))
                .filter(line -> !line.trim().startsWith("--")).collect(Collectors.joining("\n"))).replaceAll("");
        return onANewDatabase(Arrays.stream(ENDS.split(code)).map(String::trim).filter(sql -> !sql.isEmpty())
                .collect(Collectors.toList()));
    }

    // The statements without the clean-up of an earlier install some scripts begin with (Quartz's Oracle script
    // deletes from and drops each table first), which on a new database fails on the real database too, and without
    // the USE of the database to install into (Quartz's SQL Server script names a placeholder), which a stand-in's
    // connection already is, or the IF EXISTS (...) DROP and IF OBJECT_ID(...) IS NOT NULL guards a SQL Server or
    // Sybase script clears an earlier install's objects with (Quartz's); a DROP ... IF EXISTS doesn't fail, so is kept
    private static List<String> onANewDatabase(final List<String> statements) {
        int first = 0;
        while (first < statements.size() && CLEAN_UP.matcher(statements.get(first)).find()) {
            first++;
        }
        return statements.subList(first, statements.size());
    }
}
