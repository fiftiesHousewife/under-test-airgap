package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

// The data the kept tests load, as resources/airgap/data/<database>/<table>.csv: every version of a table's rows the
// explorer's run kept, joined from the files it wrote them in, calls-data/<database>/<table>/<first number>.csv beside
// its behaviours, in the order of their numbers, under the first file's header. A test names the versions it loads; one
// that met a table empty names none, and needs no file. Each change to a database's schema the run kept is copied as it
// is, <database>/~schema/<number>.sql, for a test that met it to replay.
final class DataFiles {

    static final String FOLDER = BehaviourTests.RESOURCES + "airgap/data/";
    private static final String SCHEMA = "~schema";
    private static final Pattern EMPTY = Pattern.compile("@(?:$|[#;])");

    private DataFiles() {
    }

    // start: each table's state at the explorer's start, which the tests check the tables against
    static Map<String, String> of(final File folder, final Collection<List<Map<?, ?>>> kept, final List<String> start)
            throws IOException {
        final Set<String> tables = new TreeSet<>();
        final List<String> data = new ArrayList<>(start);
        kept.forEach(each -> each.forEach(behaviour -> {
            data.addAll(Values.texts(behaviour, "data"));
            data.addAll(Values.texts(behaviour, RowsAfter.KEY));
        }));
        data.stream().filter(DataFiles::holdsRows)
                .forEach(state -> tables.add(state.substring(0, state.indexOf('@'))));
        final File[] written = folder.listFiles(file -> file.isDirectory() && file.getName().endsWith("-data"));
        final Map<String, String> files = new TreeMap<>();
        for (final String table : tables) {
            if (table.endsWith("/" + SCHEMA)) {
                files.putAll(changesIn(written, table));
            } else {
                files.put(FOLDER + table + ".csv", joined(versionsOf(written, table)));
            }
        }
        return files;
    }

    // Each change to a database's schema the explorer's run kept, <database>/~schema/<number>.sql, as it is
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's own folder, and a database's name the"
            + " explorer wrote")
    private static Map<String, String> changesIn(final File[] folders, final String schema) throws IOException {
        final Map<String, String> changes = new TreeMap<>();
        for (final File folder : folders == null ? new File[0] : folders) {
            for (final File each : filesIn(new File(folder, schema), ".sql")) {
                changes.put(FOLDER + schema + "/" + each.getName(), TextFiles.read(each));
            }
        }
        return changes;
    }

    private static String joined(final File[] versions) throws IOException {
        final StringBuilder all = new StringBuilder();
        for (final File each : versions) {
            final String text = TextFiles.read(each);
            all.append(all.length() == 0 ? text : text.substring(text.indexOf('\n') + 1));
        }
        return all.toString();
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's own folder, and a table's name the"
            + " explorer wrote")
    private static File[] versionsOf(final File[] folders, final String table) throws IOException {
        for (final File folder : folders == null ? new File[0] : folders) {
            final File[] versions = filesIn(new File(folder, table), ".csv");
            if (versions.length > 0) {
                Arrays.sort(versions, Comparator.comparingLong(file -> Long.parseLong(file.getName()
                        .replace(".csv", ""))));
                return versions;
            }
        }
        throw new IOException("airgap: no rows of " + table + " the explorer kept, beside its behaviours");
    }

    private static File[] filesIn(final File folder, final String ending) {
        final File[] files = folder.listFiles(file -> file.getName().endsWith(ending));
        return files == null ? new File[0] : files;
    }

    // A state with no row ranges after its @, before a next identity value (#57) or the columns left out (;), is of a
    // table met empty, with no file of rows
    static boolean holdsRows(final String state) {
        return !EMPTY.matcher(state).find();
    }
}
