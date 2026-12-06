package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What the agent recorded of the SQL an application sent, from one or more of its {@code <report>-sql.jsonl} files:
 * each statement's shape, the columns read by name from each one's results with their getters, and the setters each
 * placeholder's value was bound by. The lines it has no use for are passed over.
 */
public final class Recorded {

    private static final Set<Integer> H2_TABLE_NOT_FOUND = new HashSet<>(Arrays.asList(42_102, 42_103, 42_104));

    private final String dialect;
    private final Map<String, RecordedStatement> statements = new LinkedHashMap<>();
    private final List<String[]> columns = new ArrayList<>();
    private final Map<String, Set<String>> bound = new HashMap<>();
    private final Map<String, Integer> rejected = new HashMap<>();
    private final Set<String> rejectedWhenSent = new HashSet<>();

    private Recorded(final String dialect) {
        this.dialect = dialect;
    }

    /**
     * @param files the record's files, oldest first
     * @param dialect the dialect of the statements to read, or null for all
     * @return what they hold of that dialect's statements
     * @throws IOException if one can't be read
     * @throws IllegalArgumentException if a line isn't JSON
     */
    public static Recorded read(final List<Path> files, final String dialect) throws IOException {
        final List<String> lines = new ArrayList<>();
        for (final Path file : files) {
            lines.addAll(Files.readAllLines(file, StandardCharsets.UTF_8));
        }
        return of(lines, dialect);
    }

    /**
     * @param lines the record's lines, in order
     * @param dialect the dialect of the statements to read, or null for all
     * @return what they hold of that dialect's statements
     * @throws IllegalArgumentException if a line isn't JSON
     */
    public static Recorded of(final List<String> lines, final String dialect) {
        final Recorded recorded = new Recorded(dialect);
        for (final String line : lines) {
            if (!line.trim().isEmpty()) {
                recorded.add(Values.object(JsonText.parse(line), "a line of the SQL record"));
            }
        }
        return recorded;
    }

    @SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "Columns' names matched ignoring case, as SQL does")
    private void add(final Map<?, ?> line) {
        final String kind = Values.text(line, "line", "");
        final String id = Values.text(line, "id", "");
        if ("statement".equals(kind) && isOfDialect(line)) {
            statements.putIfAbsent(id, new RecordedStatement(Values.text(line, "sql", ""),
                    Values.texts(line, "placeholders"), Values.text(line, "caller", "(unknown)")));
        } else if ("column".equals(kind)) {
            columns.add(new String[] {id, Values.text(line, "column", "").toLowerCase(Locale.ROOT),
                    Values.text(line, "read_as", "")});
        } else {
            addBoundOrRejected(kind, id, line);
        }
    }

    private void addBoundOrRejected(final String kind, final String id, final Map<?, ?> line) {
        if ("bound".equals(kind)) {
            bound.computeIfAbsent(id + " " + Values.number(line, "position", 0), key -> new LinkedHashSet<>())
                    .add(Values.text(line, "set_as", ""));
        } else if ("rejected".equals(kind) || "failed".equals(kind)) {
            rejected.putIfAbsent(id, Values.number(line, "code", 0));
            if ("rejected".equals(kind)) {
                rejectedWhenSent.add(id);
            }
        }
    }

    private boolean isOfDialect(final Map<?, ?> line) {
        return dialect == null || dialect.equals(Values.text(line, "dialect", ""));
    }

    /** @return each statement by its shape's id, in the order first recorded */
    public Map<String, RecordedStatement> getStatements() {
        return Collections.unmodifiableMap(statements);
    }

    /** @return the ids of the statements the database rejected, or that failed when run */
    public Set<String> getRejected() {
        return Collections.unmodifiableSet(rejected.keySet());
    }

    /**
     * @param id a statement's id
     * @return the error the database rejected it with when the application sent it, or null if it never did: a
     *     statement prepared and then failing when run, for a value, compiled
     */
    public Integer codeRejectedWhenSent(final String id) {
        return rejectedWhenSent.contains(id) ? rejected.get(id) : null;
    }

    /** @return the ids of the statements H2 rejected for a table it hasn't, on the loop's stand-in */
    public Set<String> getRejectedForMissingTable() {
        return rejected.keySet().stream().filter(id -> H2_TABLE_NOT_FOUND.contains(rejected.get(id)))
                .collect(Collectors.toSet());
    }

    /** @return each column read by name: the statement's id, the column, lowercased, and the getter */
    public List<String[]> getColumns() {
        return Collections.unmodifiableList(columns);
    }

    /**
     * @param id a statement's id
     * @param position a placeholder's position, from 1
     * @return the setters its values were bound by
     */
    public Set<String> setters(final String id, final int position) {
        return bound.getOrDefault(id + " " + position, Collections.emptySet());
    }
}
