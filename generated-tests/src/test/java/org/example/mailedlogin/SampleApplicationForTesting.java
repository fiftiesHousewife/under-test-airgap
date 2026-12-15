package org.example.mailedlogin;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * The component written for testing, standing in for the generated one in a test that runs generated tests: the
 * application serves where the test says, and its one table's rows, each an id and its values, come from the test.
 * A row of the table written that wasn't there when its rows were kept was inserted; one whose values changed was
 * updated. A row's values are named as COLUMNS names them, the id's first.
 */
public final class SampleApplicationForTesting {

    private static final AtomicReference<Running> CURRENT = new AtomicReference<>(new Running("", ArrayList::new));

    private SampleApplicationForTesting() {
    }

    /**
     * @param address where the application serves
     * @param rows the table's rows as they are now: an id, then each value, as the generated tests' row columns are
     *     named in COLUMNS
     */
    public static void serve(final String address, final Supplier<List<List<String>>> rows) {
        CURRENT.set(new Running(address, rows));
    }

    /** @return the application, as the generated tests reach it */
    public static Running running() {
        return CURRENT.get();
    }

    /** The running application, with the calls the generated tests make on it. */
    public static final class Running {

        public static final List<String> COLUMNS = List.of("id", "token", "enabled");
        private final String serving;
        private final Supplier<List<List<String>>> rows;
        private final Object keeping = new Object();
        private List<List<String>> before = new ArrayList<>();
        private String table = "";

        Running(final String address, final Supplier<List<List<String>>> rows) {
            this.serving = address;
            this.rows = rows;
        }

        public String address() {
            return serving;
        }

        public Running reset() {
            return this;
        }

        public Running load(final String... ignoredData) {
            return this;
        }

        public String[] differing(final String... ignoredData) {
            return new String[0];
        }

        public void keepRowsOf(final String... tables) {
            synchronized (keeping) {
                table = tables.length == 0 ? "" : tables[0];
                before = rows.get();
            }
        }

        public String[][] rowsWritten() {
            synchronized (keeping) {
                final List<List<String>> kept = before;
                final String written = table;
                return rows.get().stream().filter(row -> !kept.contains(row))
                        .map(row -> written(written, kept, row)).toArray(String[][]::new);
            }
        }

        private static String[] written(final String table, final List<List<String>> kept, final List<String> row) {
            final boolean known = kept.stream().anyMatch(each -> each.get(0).equals(row.get(0)));
            final List<String> parts = new ArrayList<>(List.of(table, known ? "updated" : "inserted"));
            for (int at = 0; at < COLUMNS.size(); at++) {
                parts.add(COLUMNS.get(at));
                parts.add(row.get(at));
            }
            return parts.toArray(new String[0]);
        }
    }
}
