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

// The data the kept tests load, as resources/airgap/data/<database>/<table>.csv: every version of a table's rows the
// explorer's run kept, joined from the files it wrote them in, calls-data/<database>/<table>/<first number>.csv beside
// its behaviours, in the order of their numbers, under the first file's header. A test names the versions it loads; one
// that met a table empty names none, and needs no file.
final class DataFiles {

    static final String FOLDER = BehaviourTests.RESOURCES + "airgap/data/";
    private static final String START_LOG = "-data-start.jsonl";

    private DataFiles() {
    }

    // start: each table's state at the explorer's start, which the tests check the tables against
    static Map<String, String> of(final File folder, final Collection<List<Map<?, ?>>> kept, final List<String> start)
            throws IOException {
        final Set<String> tables = new TreeSet<>();
        final List<String> data = new ArrayList<>(start);
        kept.forEach(each -> each.forEach(behaviour -> data.addAll(Values.texts(behaviour, "data"))));
        data.stream().filter(state -> !state.endsWith("@"))
                .forEach(state -> tables.add(state.substring(0, state.indexOf('@'))));
        final File[] written = folder.listFiles(file -> file.isDirectory() && file.getName().endsWith("-data"));
        final Map<String, String> files = new TreeMap<>();
        for (final String table : tables) {
            files.put(FOLDER + table + ".csv", joined(versionsOf(written, table)));
        }
        return files;
    }

    // The log of each table's state at the explorer's start, <report>-data-start.jsonl beside the behaviours; null if
    // there is none
    static File startLogIn(final File folder) {
        final File[] logs = folder.listFiles(file -> file.getName().endsWith(START_LOG));
        return logs == null || logs.length == 0 ? null : logs[0];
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
            final File[] versions = csvIn(new File(folder, table));
            if (versions.length > 0) {
                Arrays.sort(versions, Comparator.comparingLong(file -> Long.parseLong(file.getName()
                        .replace(".csv", ""))));
                return versions;
            }
        }
        throw new IOException("airgap: no rows of " + table + " the explorer kept, beside its behaviours");
    }

    private static File[] csvIn(final File folder) {
        final File[] files = folder.listFiles(file -> file.getName().endsWith(".csv"));
        return files == null ? new File[0] : files;
    }
}
