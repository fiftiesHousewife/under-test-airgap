package io.github.fiftieshousewife.airgap.localstart.schemas;

import io.github.fiftieshousewife.airgap.localstart.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.StatementReader;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// Rows a person keeps for a database whose schema the loop infers, in testing/airgap-schemas/<system>.rows.sql:
// INSERTs that list their columns, each ending in ; at the end of a line, -- comments allowed, such as a user the
// application's login needs. Each is written into the inferred schema in place of the made-up row for its table, once
// the table and every column it names have been inferred; until then, as a comment saying what is missing, so a row
// never stops a start.
final class KeptRows {

    private static final Pattern COMMENT = Pattern.compile("\\s*--.*$");

    private final List<String> rows;
    private final List<ReadStatement> statements;

    private KeptRows(final List<String> rows) {
        this.rows = rows;
        this.statements = rows.stream().map(StatementReader::read).collect(Collectors.toList());
    }

    static KeptRows read(final File file) throws IOException {
        if (file == null || !file.isFile()) {
            return new KeptRows(Collections.<String>emptyList());
        }
        final List<String> rows = new ArrayList<>();
        final StringBuilder current = new StringBuilder();
        for (final String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
            current.append(COMMENT.matcher(line).replaceFirst("")).append(' ');
            final String row = current.toString().trim();
            if (row.endsWith(";")) {
                rows.add(row.substring(0, row.length() - 1).trim());
                current.setLength(0);
            }
        }
        return new KeptRows(rows);
    }

    // Whether a kept row is for the table, made or not
    boolean isFor(final String table) {
        return statements.stream().anyMatch(row -> table.equals(tableOf(row)));
    }

    // Each row, as a statement where it fits the schema, as a comment saying what is missing where it doesn't
    String of(final InferredSchema schema) {
        final StringBuilder written = new StringBuilder();
        for (int each = 0; each < rows.size(); each++) {
            final String missing = missing(statements.get(each), schema);
            written.append(missing == null ? rows.get(each) + ";\n"
                    : "-- airgap: a kept row not made yet, " + missing + "\n");
        }
        return written.toString();
    }

    // What the schema lacks for the row, or null if nothing
    private static String missing(final ReadStatement row, final InferredSchema schema) {
        final InferredTable table = schema.find(String.valueOf(tableOf(row)));
        if (table == null || row.getValues().getColumns().isEmpty()) {
            return "since no table " + tableOf(row) + " is inferred, or it lists no columns";
        }
        final List<String> lacking = row.getValues().getColumns().stream().filter(column -> !table.has(column))
                .collect(Collectors.toList());
        return lacking.isEmpty() ? null : "since " + table.getName() + " has no column " + String.join(", ", lacking);
    }

    private static String tableOf(final ReadStatement row) {
        return "insert".equals(row.getKind()) && !row.getTables().isEmpty() ? row.getTables().get(0) : null;
    }
}
