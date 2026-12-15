package io.github.fiftieshousewife.airgap.localstart.behaviourtests.written;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.secondstart.Csv;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

// Each version of a table's rows the explorer's run kept, by its number, from the files the stand-in wrote them in,
// <report>-data/<database>/<table>/<first number>.csv in the loop's folder; each row's columns by their lowercased
// names, its number left out
final class SavedRows {

    private static final String NUMBER = "airgap_row";

    private final File kept;
    private final Map<String, Map<Long, Map<String, String>>> read = new HashMap<>();

    SavedRows(final File kept) {
        this.kept = kept;
    }

    Map<Long, Map<String, String>> of(final String table) {
        return read.computeIfAbsent(table, named -> Arrays.stream(filesOf(named)).map(SavedRows::rowsIn)
                .flatMap(rows -> rows.subList(1, rows.size()).stream().map(row -> columns(rows.get(0), row)))
                .collect(HashMap::new, (all, row) -> all.put(Long.parseLong(row.remove(NUMBER)), row), Map::putAll));
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's own folder, and a table's name the"
            + " explorer wrote")
    private File[] filesOf(final String table) {
        return Arrays.stream(Optional.ofNullable(kept.listFiles(file -> file.isDirectory()
                && file.getName().endsWith("-data"))).orElse(new File[0]))
                .map(folder -> new File(folder, table).listFiles((ignoredDir, name) -> name.endsWith(".csv")))
                .filter(versions -> versions != null && versions.length > 0).findFirst().orElse(new File[0]);
    }

    private static List<List<String>> rowsIn(final File file) {
        try {
            return Csv.rows(TextFiles.read(file));
        } catch (final IOException failed) {
            throw new UncheckedIOException(failed);
        }
    }

    private static Map<String, String> columns(final List<String> header, final List<String> row) {
        return IntStream.range(0, Math.min(header.size(), row.size())).boxed().collect(LinkedHashMap::new,
                (all, at) -> all.put(header.get(at).toLowerCase(Locale.ROOT), row.get(at)), Map::putAll);
    }
}
