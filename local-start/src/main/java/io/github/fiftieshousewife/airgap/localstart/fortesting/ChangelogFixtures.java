package io.github.fiftieshousewife.airgap.localstart.fortesting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

// Each database's schema as a fixture beside the tests, airgap/<system>/changelog.sql in their resources, for the
// component to run on its stand-in database with Liquibase. A schema the project keeps is one changeset, written again
// as the person changes it; for an inferred one, what the loop has found since the fixture was written is appended as
// new changesets, and what is written is never changed (see ChangelogDeltas).
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Systems' ids are plain names, checked when read")
final class ChangelogFixtures {

    static final String FOLDER = "airgap/";
    static final String FILE = "/changelog.sql";

    private ChangelogFixtures() {
    }

    static List<String> written(final SchemaFiles schemas, final List<ExternalSystem> systems, final File resources)
            throws IOException {
        final List<String> rows = new ArrayList<>();
        for (final ExternalSystem system : systems) {
            final File fixture = new File(resources, FOLDER + system.getId() + FILE);
            final File kept = schemas.fixtures().schema(system.getId());
            if (kept.isFile()) {
                rows.add(keptWritten(kept, fixture));
            } else if (schemas.infers(system) && schemas.changelog(system).isFile()) {
                rows.add(written(schemas.changelog(system), fixture));
            }
        }
        return rows;
    }

    // The kept schema as its fixture, unless it is the fixture, as it is once adopted
    private static String keptWritten(final File kept, final File fixture) throws IOException {
        if (kept.getCanonicalFile().equals(fixture.getCanonicalFile())) {
            return "[=] " + WrittenFiles.shown(fixture) + ", the schema the project keeps";
        }
        return IntoProject.write(fixture, Fixtures.KEPT_HEADER + TextFiles.read(kept));
    }

    private static String written(final File fresh, final File fixture) throws IOException {
        final String existing = fixture.isFile() ? TextFiles.read(fixture) : "";
        return appended(fixture, existing, ChangelogDeltas.appended(existing, TextFiles.read(fresh)));
    }

    // Written in place: only appended to, so a fixture already adopted keeps every changeset it had
    private static String appended(final File fixture, final String existing, final String updated)
            throws IOException {
        if (updated.equals(existing)) {
            return "[=] " + WrittenFiles.shown(fixture) + ", already as written";
        }
        TextFiles.write(fixture, updated);
        return "[+] " + WrittenFiles.shown(fixture) + (existing.isEmpty() ? "" : ", with what was found since added");
    }
}
