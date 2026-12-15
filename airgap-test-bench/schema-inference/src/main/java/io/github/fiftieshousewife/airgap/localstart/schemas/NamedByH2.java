package io.github.fiftieshousewife.airgap.localstart.schemas;

import io.github.fiftieshousewife.airgap.localstart.schemas.check.Checked;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.RecordedStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.StatementReader;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The columns H2 named as missing when the statement check rejected a statement (Column "isbn" not found), where the
// reader of statements missed them: each put in the table its qualifier names, or the statement's only table, and
// remembered for every inference after, marked as named only by H2. A column of a table not inferred is passed over.
final class NamedByH2 {

    private static final int COLUMN_NOT_FOUND = 42_122;
    private static final Pattern COLUMN = Pattern.compile("Column \"([^\"]+)\" not found");

    private final Map<String, Set<String>> named = new TreeMap<>();

    // Adds what H2 named to the schema
    void addTo(final InferredSchema schema) {
        named.forEach((table, columns) -> {
            final InferredTable found = schema.find(table);
            columns.stream().filter(column -> found != null && !found.has(column)).forEach(column -> found
                    .column(column).note("airgap: named only by H2, rejecting a statement for want of it"));
        });
    }

    // Whether the check named a column not named before
    boolean learn(final Checked checked, final Recorded recorded) {
        final int before = count();
        for (final String id : checked.getRejected()) {
            final Matcher missing = COLUMN.matcher(checked.messageOf(id));
            final RecordedStatement statement = recorded.getStatements().get(id);
            if (checked.codeOf(id) == COLUMN_NOT_FOUND && missing.find() && statement != null) {
                add(StatementReader.read(statement.getSql()), missing);
            }
        }
        return count() > before;
    }

    // The column H2 named, qualified (o.total) or not, in the table it names or the statement's only table
    private void add(final ReadStatement read, final Matcher missing) {
        final String named = missing.group(1).toLowerCase(Locale.ROOT);
        final int dot = named.lastIndexOf('.');
        final List<String> tables = read.getTables();
        final String only = tables.size() == 1 ? tables.get(0) : null;
        final String table = dot >= 0 ? read.tableOf(named.substring(0, dot)) : only;
        if (table != null) {
            this.named.computeIfAbsent(table, ignoredKey -> new TreeSet<>()).add(named.substring(dot + 1));
        }
    }

    private int count() {
        return named.values().stream().mapToInt(Set::size).sum();
    }
}
