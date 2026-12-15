package io.github.fiftieshousewife.airgap.testbench.fortesting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.databases.ProcedureStubs;
import io.github.fiftieshousewife.airgap.testbench.files.TextFiles;
import io.github.fiftieshousewife.airgap.testbench.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.testbench.settings.ExternalSystem;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// The fixtures the test bench keeps writing once the component is adopted, into its resources: each inferred schema's
// changelog, appended to as the loop finds more, and each system's stubs.txt, built again from the procedures' stubs
// kept beside it, since it is only ever their copy. The component's sources and settings are the project's own by then.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Systems' ids are plain names, checked when read")
final class AdoptedFixtures {

    private AdoptedFixtures() {
    }

    static List<String> written(final SchemaFiles schemas, final List<ExternalSystem> systems, final File resources)
            throws IOException {
        final List<String> rows = new ArrayList<>(Collections.singletonList("[=] the component written for testing is"
                + " adopted in " + ForTesting.ADOPTED + ", so the test bench writes only its fixtures there"));
        for (final ExternalSystem system : systems) {
            final List<String> stubs = ProcedureStubs.lines(schemas.fixtures(), system);
            if (stubs != null) {
                rows.add(copied(stubs, new File(resources, ChangelogFixtures.FOLDER + system.getId() + "/stubs.txt")));
            }
        }
        rows.addAll(ChangelogFixtures.written(schemas, systems, resources));
        return rows;
    }

    private static String copied(final List<String> lines, final File fixture) throws IOException {
        final String text = String.join("\n", lines) + "\n";
        if (fixture.isFile() && TextFiles.read(fixture).equals(text)) {
            return "[=] " + WrittenFiles.shown(fixture) + ", already as written";
        }
        TextFiles.write(fixture, text);
        return "[+] " + WrittenFiles.shown(fixture);
    }
}
