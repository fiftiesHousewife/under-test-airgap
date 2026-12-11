package io.github.fiftieshousewife.airgap.localstart.files;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

// Moves the files a project keeps under `testing/` into the adopted fixtures, once there are any: each schema into
// `airgap/<system>/changelog.sql` as the kept changeset, its rows into `rows.sql`, each procedure's stub into
// `procedures/`, and a stand-in server's answers into `answers.json`. A file whose fixture is already there with the
// same text is deleted; one whose fixture differs is left for a person to merge, since the loop reads the fixture. Each
// file gets a console row.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Files under the build's own testing folder")
final class FixtureMoves {

    private static final String ROWS = ".rows.sql";

    private final File root;
    private final Fixtures fixtures;
    private final List<String> rows = new ArrayList<>();

    private FixtureMoves(final File root, final Fixtures fixtures) {
        this.root = root;
        this.fixtures = fixtures;
    }

    // A console row for each file moved, or left because its fixture differs; none until the fixtures are adopted
    static List<String> moved(final File root, final Fixtures fixtures) throws IOException {
        if (!fixtures.areAdopted()) {
            return Collections.emptyList();
        }
        final FixtureMoves moves = new FixtureMoves(root, fixtures);
        moves.schemas();
        moves.procedures();
        moves.answers();
        return new ArrayList<>(moves.rows);
    }

    private void schemas() throws IOException {
        for (final File old : filesIn(new File(root, Fixtures.OLD_SCHEMAS), ".sql")) {
            final String name = old.getName();
            if (name.endsWith(ROWS)) {
                move(old, new File(fixtures.of(idOf(name, ROWS)), "rows.sql"), TextFiles.read(old));
            } else {
                move(old, new File(fixtures.of(idOf(name, ".sql")), "changelog.sql"),
                        Fixtures.KEPT_HEADER + TextFiles.read(old));
            }
        }
        deleteIfEmpty(new File(root, Fixtures.OLD_SCHEMAS));
    }

    private void procedures() throws IOException {
        final File folder = new File(root, Fixtures.OLD_PROCEDURES);
        for (final File system : foldersIn(folder)) {
            for (final File old : filesIn(system, ".json")) {
                move(old, new File(fixtures.of(system.getName()), "procedures/" + old.getName()), TextFiles.read(old));
            }
            deleteIfEmpty(system);
        }
        deleteIfEmpty(folder);
    }

    private void answers() throws IOException {
        for (final File old : filesIn(new File(root, Fixtures.OLD_ANSWERS), ".json")) {
            move(old, new File(fixtures.of(idOf(old.getName(), ".json")), "answers.json"), TextFiles.read(old));
        }
        deleteIfEmpty(new File(root, Fixtures.OLD_ANSWERS));
    }

    // text: what the fixture holds once the old file is moved
    private void move(final File old, final File fixture, final String text) throws IOException {
        if (!fixture.exists()) {
            TextFiles.write(fixture, text);
            Files.delete(old.toPath());
            rows.add("[~] moved " + old + " to " + fixture);
        } else if (holds(fixture, text)) {
            Files.delete(old.toPath());
            rows.add("[~] deleted " + old + ": " + fixture + " already holds it");
        } else {
            rows.add("[!] " + old + " differs from " + fixture + ", which the loop reads: merge what it needs into the"
                    + " fixture and delete it");
        }
    }

    // Whether the fixture holds the text: for a schema, the kept changeset's statements, whatever its header says,
    // with any changesets appended since
    private static boolean holds(final File fixture, final String text) throws IOException {
        final String held = TextFiles.read(fixture);
        final int kept = text.indexOf(Fixtures.KEPT_CHANGESET);
        if (kept < 0) {
            return held.equals(text);
        }
        final int heldAt = held.indexOf(Fixtures.KEPT_CHANGESET);
        return heldAt >= 0 && held.substring(heldAt).startsWith(text.substring(kept));
    }

    private static List<File> filesIn(final File folder, final String ending) {
        final File[] files = folder.listFiles((ignoredDir, name) -> name.endsWith(ending));
        if (files == null) {
            return Collections.emptyList();
        }
        Arrays.sort(files);
        return Arrays.asList(files);
    }

    private static List<File> foldersIn(final File folder) {
        final File[] folders = folder.listFiles(File::isDirectory);
        if (folders == null) {
            return Collections.emptyList();
        }
        Arrays.sort(folders);
        return Arrays.asList(folders);
    }

    private static String idOf(final String name, final String ending) {
        return name.substring(0, name.length() - ending.length());
    }

    private static void deleteIfEmpty(final File folder) throws IOException {
        final String[] left = folder.list();
        if (left != null && left.length == 0) {
            Files.delete(folder.toPath());
        }
    }
}
