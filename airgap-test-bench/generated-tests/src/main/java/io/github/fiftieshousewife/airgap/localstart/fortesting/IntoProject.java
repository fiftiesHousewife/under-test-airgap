package io.github.fiftieshousewife.airgap.localstart.fortesting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// A file of the component written for testing, written where it goes, but never over a file the project has: a
// different one is written beside it, its name ending .proposed, for a person to compare.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The start's own command and the build's root")
final class IntoProject {

    private IntoProject() {
    }

    // The folder, emptied first if it is the one airgap generates the tests into, which every run writes again: no file
    // in it is the project's own, and a file this run doesn't write is from an earlier run
    static File emptiedIfGenerated(final File base) throws IOException {
        if (base.toPath().endsWith(ForTesting.GENERATED) && base.isDirectory()) {
            try (Stream<Path> all = Files.walk(base.toPath())) {
                for (final Path each : all.sorted(Comparator.reverseOrder()).collect(Collectors.toList())) {
                    Files.delete(each);
                }
            }
        }
        return base;
    }

    // A console row saying what was written where, or why not
    static String write(final File file, final String text) throws IOException {
        if (!file.isFile()) {
            TextFiles.write(file, text);
            return "[+] " + WrittenFiles.shown(file);
        }
        if (TextFiles.read(file).equals(text)) {
            return "[=] " + WrittenFiles.shown(file) + ", already as written";
        }
        final File proposed = new File(file.getPath() + ".proposed");
        TextFiles.write(proposed, text);
        return "[-] " + WrittenFiles.shown(file) + " is the project's own, so airgap's is beside it, "
                + proposed.getName();
    }

    // The rows for many files in one folder as one, with how many were written and how many were already so; a row
    // Each file written in the folder given, at the path placed from its own, with a console row each
    static List<String> written(final File base, final Map<String, String> files, final UnaryOperator<String> placed)
            throws IOException {
        final List<String> rows = new ArrayList<>();
        for (final Map.Entry<String, String> file : files.entrySet()) {
            rows.add(write(new File(base, placed.apply(file.getKey())), file.getValue()));
        }
        return rows;
    }

    // for a file kept as the project's own stays a row of its own, since a person compares it
    static List<String> summed(final List<String> rows, final String what, final File folder) {
        final List<String> summed = new ArrayList<>();
        final long wrote = rows.stream().filter(row -> row.startsWith("[+]")).count();
        final long same = rows.stream().filter(row -> row.startsWith("[=]")).count();
        if (wrote + same > 0) {
            summed.add((wrote > 0 ? "[+] " : "[=] ") + what + ": " + (wrote + same) + " files in " + folder
                    + (same > 0 ? ", " + same + " already as written" : ""));
        }
        rows.stream().filter(row -> row.startsWith("[-]")).forEach(summed::add);
        return summed;
    }
}
