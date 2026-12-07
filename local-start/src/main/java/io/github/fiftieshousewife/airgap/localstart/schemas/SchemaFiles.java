package io.github.fiftieshousewife.airgap.localstart.schemas;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.io.File;

/**
 * Where a database's schema is, for H2 standing in for it: the project's own, which a person keeps and the loop never
 * writes, in the adopted fixtures' {@code airgap/<system>/changelog.sql} or else {@code testing/airgap-schemas/
 * <system>.sql} (see {@link Fixtures}); or, for a system whose schema the loop infers and the
 * project keeps none, the loop's, in {@code schemas/<system>.sql} in its folder, for a person to review and copy, with
 * the same schema as a Liquibase changelog beside it, in {@code schemas/<system>.changelog.sql}.
 * {@code KEPT} is the folder, under the build's root, of the schemas a project keeps.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Systems' ids are plain names, checked when read")
public final class SchemaFiles {

    public static final String KEPT = Fixtures.OLD_SCHEMAS;

    private final File buildRoot;
    private final Fixtures kept;
    private final File folder;

    /**
     * @param root the build's root, which is also the module's
     * @param folder the loop's folder
     */
    public SchemaFiles(final File root, final File folder) {
        this(root, null, folder);
    }

    /**
     * @param root the build's root
     * @param project the module's folder, where the component's fixtures are adopted; null for the build's root
     * @param folder the loop's folder
     */
    public SchemaFiles(final File root, final File project, final File folder) {
        this.buildRoot = root;
        this.kept = Fixtures.of(root, project);
        this.folder = folder;
    }

    /** @return where the files a person keeps for each system are */
    public Fixtures fixtures() {
        return kept;
    }

    /** @return the build's root, under which a project keeps its schemas and its procedures' stubs */
    public File root() {
        return buildRoot;
    }

    /**
     * @param system a system H2 stands in for
     * @return the file of its schema the stand-in makes, or null if it has none
     */
    public File of(final ExternalSystem system) {
        final File schema = kept.schema(system.getId());
        if (schema.isFile()) {
            return schema;
        }
        return system.isInferringSchema() ? inferred(system) : null;
    }

    /** @param system a system @return whether the loop infers its schema: it is asked to, and the project keeps none */
    public boolean infers(final ExternalSystem system) {
        return system.isInferringSchema() && inferred(system).equals(of(system));
    }

    /** @param system a system @return the rows the project keeps for its inferred schema, if it keeps any */
    public File rows(final ExternalSystem system) {
        return kept.rows(system.getId());
    }

    /** @param system a system @return the file the loop writes its inferred schema to */
    public File inferred(final ExternalSystem system) {
        return new File(folder, "schemas/" + system.getId() + ".sql");
    }

    /** @param system a system @return the file the loop writes every piece of evidence for its inferred schema to */
    public File evidence(final ExternalSystem system) {
        return new File(folder, "schemas/" + system.getId() + ".evidence.json");
    }

    /** @param system a system @return the file the loop writes its inferred schema to as a Liquibase changelog */
    public File changelog(final ExternalSystem system) {
        return new File(folder, "schemas/" + system.getId() + ".changelog.sql");
    }
}
