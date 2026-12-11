package io.github.fiftieshousewife.airgap.localstart.accepting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

// Inferred schemas, and the answers built for stand-in servers, from the loop's folder, each with where it is kept: in
// testing/, or once the fixtures are adopted, the answers in airgap/<system>/answers.json. An inferred schema is then
// its changelog fixture already, appended to as the loop finds more, so it isn't accepted again.
final class BuiltThings {

    static final String SCHEMA = "an inferred schema";
    static final String ANSWERS = "built responses";

    private BuiltThings() {
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Names of files the loop wrote in its own folder")
    static List<Built> in(final File root, final Fixtures fixtures, final File folder) {
        final List<Built> built = new ArrayList<>();
        filesEndingIn(new File(folder, "schemas"), ".sql").stream().filter(file -> !fixtures.areAdopted()
                && !file.getName().endsWith(".changelog.sql")).forEach(file -> built.add(new Built(SCHEMA,
                        systemOf(file, ".sql"), file, new File(root, Fixtures.OLD_SCHEMAS + "/" + file.getName()))));
        filesEndingIn(new File(folder, "stand-ins"), ".json").forEach(file -> built.add(new Built(ANSWERS,
                systemOf(file, ".json"), file, answersKept(root, fixtures, systemOf(file, ".json")))));
        return built;
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "A system's id from the loop's own file names")
    private static File answersKept(final File root, final Fixtures fixtures, final String system) {
        return fixtures.areAdopted() ? new File(fixtures.of(system), "answers.json")
                : new File(root, Fixtures.OLD_ANSWERS + "/" + system + ".json");
    }

    private static List<File> filesEndingIn(final File directory, final String ending) {
        final File[] files = directory.listFiles((ignoredDir, name) -> name.endsWith(ending));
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
