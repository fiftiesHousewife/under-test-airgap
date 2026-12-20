package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.io.PrintStream;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Fresh values for a body's fields that a unique column of a table the handler makes already holds: the insert would
 * break the column's index. A field is taken as the column's when the column holds the field's value and is named as
 * the field is, in snake case, so a value that only happens to be equal is kept.
 */
public final class UniqueValues {

    private static final Pattern UUID_TEXT = Pattern.compile("\\p{XDigit}{8}(-\\p{XDigit}{4}){3}-\\p{XDigit}{12}");
    private static final Pattern WORD_START = Pattern.compile("([a-z0-9])([A-Z])");
    private static final int MOST_TRIES = 50;
    private final DbRows rows;

    /** @param rows the stand-in database's rows, through its open connection */
    public UniqueValues(final DbRows rows) {
        this.rows = rows;
    }

    /**
     * @param handler the method a route runs, whose made rows' tables are checked
     * @param body the body chosen
     * @param log where the tables and the fields given fresh values are written
     * @return the body, each value a unique column of those tables already holds changed to one it doesn't
     */
    public Map<String, Object> freshFor(final MethodRef handler, final Map<String, Object> body,
            final PrintStream log) {
        final Set<String> tables = new Makers(rows).saves(handler)
                .stream()
                .map(rows.entities::table)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(TreeSet::new));
        final Map<String, Object> fresh = fresh(tables, body);
        log.printf(Locale.ROOT, "makes rows in %s; fresh values for %s%n", tables,
                PathFields.changedFields(body, fresh));
        return fresh;
    }

    /**
     * @param tables the tables the handler makes rows in
     * @param body the body chosen
     * @return the body, each value a unique column of those tables already holds changed to one it doesn't
     */
    public Map<String, Object> fresh(final Collection<String> tables, final Map<String, Object> body) {
        final Map<String, Object> out = new LinkedHashMap<>(body);
        if (rows.db == null) {
            return out;
        }
        tables.stream()
                .flatMap(table -> UniqueColumns.of(rows.db, table).stream())
                .forEach(column -> out.replaceAll((field, value) ->
                        isTaken(column, field, value) ? freshValue(column, (String) value) : value));
        return out;
    }

    @SuppressFBWarnings(value = "IMPROPER_UNICODE",
            justification = "A column's name from the database's metadata and a JSON field's name, both identifiers")
    private boolean isTaken(final UniqueColumns.Column column, final String field, final Object value) {
        return value instanceof String && column.name.toUpperCase(Locale.ROOT).equals(snake(field))
                && holds(column, value);
    }

    private static String snake(final String field) {
        return WORD_START.matcher(field).replaceAll("$1_$2").toUpperCase(Locale.ROOT);
    }

    private String freshValue(final UniqueColumns.Column column, final String taken) {
        for (int n = 1; n <= MOST_TRIES; n++) {
            final String tried = UUID_TEXT.matcher(taken).matches() ? UUID.randomUUID().toString()
                    : numbered(taken, n, column.size);
            if (!holds(column, tried)) {
                return tried;
            }
        }
        return taken;
    }

    // The value with a number at its end, cut to fit the column
    private static String numbered(final String taken, final int n, final int size) {
        final String number = Integer.toString(n);
        final int kept = Math.max(0, Math.min(taken.length(), size - number.length()));
        return taken.substring(0, kept) + number;
    }

    @SuppressFBWarnings(value = {"SQL_INJECTION_JDBC", "SQL_PREPARED_STATEMENT_GENERATED_FROM_NONCONSTANT_STRING"},
            justification = "The table's and column's names come from the database's own metadata; the value is bound")
    private boolean holds(final UniqueColumns.Column column, final Object value) {
        try (PreparedStatement s = rows.db.prepareStatement(Sql.of("SELECT 1 FROM {} WHERE {} = ? LIMIT 1",
                Sql.name(column.table), Sql.name(column.name)).toString())) {
            s.setObject(1, value);
            try (ResultSet r = s.executeQuery()) {
                return r.next();
            }
        } catch (SQLException e) {
            return false;
        }
    }
}
