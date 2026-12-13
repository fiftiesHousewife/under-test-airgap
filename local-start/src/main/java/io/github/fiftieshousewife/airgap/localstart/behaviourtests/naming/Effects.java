package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import io.github.fiftieshousewife.airgap.localstart.behaviourtests.written.RowsWritten;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.StatementReader;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// What a behaviour's request wrote, in words, from the rows its test checks (see RowsWritten), else the statements it
// ran: "adds a row to the label table", "updates a row in the label table and deletes a row from the operation and
// label tables"; "writes no row" for a request that changes data by its method but wrote none; nothing for a read, or
// a behaviour with no statements kept
final class Effects {

    private static final List<String> KINDS = Arrays.asList("insert", "update", "delete");
    private static final Map<String, String> PHRASES = new LinkedHashMap<>();
    private static final List<String> READING = Arrays.asList("GET", "HEAD", "OPTIONS");

    static {
        PHRASES.put("insert", "adds a row to ");
        PHRASES.put("update", "updates a row in ");
        PHRASES.put("delete", "deletes a row from ");
    }

    private Effects() {
    }

    static String of(final Map<?, ?> behaviour) {
        final boolean reading = READING.contains(Values.text(behaviour, "method", "GET"));
        return !behaviour.containsKey("statements") || reading ? "" : phrased(behaviour);
    }

    private static String phrased(final Map<?, ?> behaviour) {
        final Map<String, Set<String>> written = fromRows(behaviour);
        if (written.isEmpty()) {
            fromStatements(behaviour, written);
        }
        final List<String> phrases = new ArrayList<>();
        KINDS.stream().filter(written::containsKey).forEach(kind -> phrases.add(PHRASES.get(kind) + "the "
                + joined(new ArrayList<>(written.get(kind))) + (written.get(kind).size() > 1 ? " tables" : " table")));
        return phrases.isEmpty() ? "writes no row" : joined(phrases);
    }

    // Each kind of change, by the tables of the rows the test checks, in words
    private static Map<String, Set<String>> fromRows(final Map<?, ?> behaviour) {
        final Map<String, Set<String>> written = new LinkedHashMap<>();
        RowsWritten.tablesByChange(behaviour).forEach((change, tables) -> written.put(KINDS.stream()
                .filter(change::startsWith).findFirst().orElse(change), tables.stream()
                .map(Effects::spoken).collect(Collectors.toCollection(LinkedHashSet::new))));
        return written;
    }

    private static void fromStatements(final Map<?, ?> behaviour, final Map<String, Set<String>> written) {
        Values.texts(behaviour, "statements").stream().map(StatementReader::read)
                .filter(read -> KINDS.contains(read.getKind()) && !read.getTables().isEmpty())
                .forEach(read -> written.computeIfAbsent(read.getKind(), ignoredKind -> new LinkedHashSet<>())
                        .add(spokenTable(read)));
    }

    // The table's name without its schema or database, in words: public.bank_account gives bank account
    private static String spokenTable(final ReadStatement read) {
        return spoken(read.getTables().get(0));
    }

    private static String spoken(final String table) {
        return Words.spoken(table.substring(Math.max(table.lastIndexOf('/'), table.lastIndexOf('.')) + 1));
    }

    private static String joined(final List<String> phrases) {
        final int last = phrases.size() - 1;
        return last == 0 ? phrases.get(0) : phrases.subList(0, last).stream().collect(Collectors.joining(", "))
                + " and " + phrases.get(last);
    }
}
