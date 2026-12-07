package io.github.fiftieshousewife.airgap.localstart.fortesting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

// Each inferred schema as a fixture beside the tests, airgap/<system>/changelog.sql in their resources, for the
// component to run on its stand-in database: what the loop has found since the fixture was written is appended as new
// changesets, and what is written is never changed (see ChangelogDeltas).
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
            if (schemas.infers(system) && schemas.changelog(system).isFile()) {
                rows.add(written(schemas.changelog(system), new File(resources, FOLDER + system.getId() + FILE)));
            }
        }
        return rows;
    }

    private static String written(final File fresh, final File fixture) throws IOException {
        final String existing = fixture.isFile() ? TextFiles.read(fixture) : "";
        return appended(fixture, existing, ChangelogDeltas.appended(existing, TextFiles.read(fresh)));
    }

    // Written in place: only appended to, so a fixture already adopted keeps every changeset it had
    private static String appended(final File fixture, final String existing, final String updated)
            throws IOException {
        if (updated.equals(existing)) {
            return "[=] " + fixture + " is already as written";
        }
        TextFiles.write(fixture, updated);
        return (existing.isEmpty() ? "[+] wrote " : "[+] appended what was found since to ") + fixture;
    }
}
