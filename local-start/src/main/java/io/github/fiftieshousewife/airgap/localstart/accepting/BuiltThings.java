package io.github.fiftieshousewife.airgap.localstart.accepting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

// Inferred schemas, and the answers built for stand-in servers, from the loop's folder.
final class BuiltThings {

    static final String SCHEMA = "an inferred schema";
    static final String ANSWERS = "built responses";

    private BuiltThings() {
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Names of files the loop wrote in its own folder")
    static List<Built> in(final File root, final File folder) {
        final List<Built> built = new ArrayList<>();
        filesEndingIn(new File(folder, "schemas"), ".sql").stream().filter(file -> !file.getName()
                .endsWith(".changelog.sql")).forEach(file -> built.add(new Built(SCHEMA, systemOf(file, ".sql"), file,
                        new File(root, "testing/airgap-schemas/" + file.getName()))));
        filesEndingIn(new File(folder, "stand-ins"), ".json").forEach(file -> built.add(new Built(ANSWERS,
                systemOf(file, ".json"), file, new File(root, "testing/airgap-stand-ins/" + file.getName()))));
        return built;
    }

    private static List<File> filesEndingIn(final File directory, final String ending) {
        final File[] files = directory.listFiles((dir, name) -> name.endsWith(ending));
        if (files == null) {
            return Collections.emptyList();
        }
        Arrays.sort(files);
        return Arrays.asList(files);
    }

    private static String systemOf(final File file, final String ending) {
        return file.getName().substring(0, file.getName().length() - ending.length());
    }
}
