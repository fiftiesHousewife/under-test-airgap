package io.github.fiftieshousewife.airgap.localstart.files;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * Where the files a person keeps for each system are: in the adopted fixtures, {@code airgap/<system>/} in the
 * component written for testing's resources, once there are any; else in the project's old folders under {@code
 * testing/}, until the loop moves them. A component is adopted with Gradle once {@code src/characterization-tests} is
 * there, and with Maven once its {@code src/test/resources/airgap} is. The fixtures generated under {@code build/} are
 * never read here: they are copies, and a clean deletes them.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The build's and module's folders, and systems' ids"
        + " from the loop's settings, checked when read")
public final class Fixtures {

    public static final String OLD_SCHEMAS = "testing/airgap-schemas";
    public static final String OLD_PROCEDURES = "testing/airgap-procedures";
    public static final String OLD_ANSWERS = "testing/airgap-stand-ins";
    public static final String KEPT_CHANGESET = "-- changeset airgap:schema-kept-by-a-person";
    public static final String KEPT_HEADER = "-- liquibase formatted sql\n-- The schema a person keeps for this"
            + " system: append a changeset to change it\n\n" + KEPT_CHANGESET + "\n";
    private static final String GRADLE = "src/characterization-tests";
    private static final String MAVEN = "src/test/resources/airgap";

    private final File root;
    private final File adopted;

    private Fixtures(final File root, final File adopted) {
        this.root = root;
        this.adopted = adopted;
    }

    /**
     * @param root the build's root, under which the old folders are
     * @param project the module's folder, where the component is adopted; null for the build's root
     * @return where each system's kept files are
     */
    public static Fixtures of(final File root, final File project) {
        final File module = project == null ? root : project;
        if (new File(module, GRADLE).isDirectory()) {
            return new Fixtures(root, new File(module, GRADLE + "/resources/airgap"));
        }
        final File maven = new File(module, MAVEN);
        return new Fixtures(root, new File(module, "pom.xml").isFile() && maven.isDirectory() ? maven : null);
    }

    /** @return whether the component's fixtures are adopted, so the loop reads and writes them there */
    public boolean areAdopted() {
        return adopted != null;
    }

    /**
     * Moves the files the project keeps under {@code testing/} into the adopted fixtures, once there are any.
     *
     * @return a console row for each file moved, or left because its fixture differs
     * @throws IOException if a file can't be read, written or deleted
     */
    public List<String> movedFromTesting() throws IOException {
        return FixtureMoves.moved(root, this);
    }

    /** @param system a system's id @return its adopted fixtures' folder; null if none are adopted */
    public File of(final String system) {
        return adopted == null ? null : new File(adopted, system);
    }

    /**
     * @param system a system's id
     * @return the schema a person keeps for it: the adopted changelog that starts with the kept changeset, else the
     *     old file, which may not be there
     */
    public File schema(final String system) {
        final File changelog = adopted == null ? null : new File(of(system), "changelog.sql");
        return isKept(changelog) ? changelog : new File(root, OLD_SCHEMAS + "/" + system + ".sql");
    }

    private static boolean isKept(final File changelog) {
        try {
            return changelog != null && changelog.isFile()
                    && TextFiles.read(changelog).contains(KEPT_CHANGESET + "\n");
        } catch (IOException unreadable) {
            throw new UncheckedIOException("airgap: can't read " + changelog, unreadable);
        }
    }

    /** @param system a system's id @return the rows a person keeps for its inferred schema, which may not be there */
    public File rows(final String system) {
        return kept(system, "rows.sql", OLD_SCHEMAS + "/" + system + ".rows.sql");
    }

    /** @param system a system's id @return the folder of its stored procedures' stubs, which may not be there */
    public File procedures(final String system) {
        return kept(system, "procedures", OLD_PROCEDURES + "/" + system);
    }

    /** @param system a system's id @return its stand-in server's answers, which may not be there */
    public File answers(final String system) {
        return kept(system, "answers.json", OLD_ANSWERS + "/" + system + ".json");
    }

    // The adopted fixture where there is one, else the old file
    private File kept(final String system, final String fixture, final String old) {
        final File adoptedOne = adopted == null ? null : new File(of(system), fixture);
        return adoptedOne != null && adoptedOne.exists() ? adoptedOne : new File(root, old);
    }
}
