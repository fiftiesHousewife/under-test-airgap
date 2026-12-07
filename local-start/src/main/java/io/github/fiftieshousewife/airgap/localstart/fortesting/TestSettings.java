package io.github.fiftieshousewife.airgap.localstart.fortesting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.databases.ProcedureStubs;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.localstart.settings.Dialects;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import lombok.Builder;

// The settings that stand in for each system in a component written for testing, each with why, and a row for each
// system they can't stand in for yet. A database H2 stood in for inside the application keeps the value local start
// gave it; one H2 stood in for in its dialect gets airgap's driver, and its schema from a changelog fixture, which the
// component runs with Liquibase before the application starts.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The start's own command and the build's root")
@Builder
final class TestSettings {

    private static final String IN_PROCESS = "in-process-server";
    private static final String IN_DIALECT = "h2-in-dialect";

    private final File root;
    private final File project;
    private final File folder;
    @Builder.Default
    private final Layout layout = Layout.GENERATED;
    private final InProcess inProcess;
    private final Map<String, String[]> written = new TreeMap<>();
    private final List<String> notWritten = new ArrayList<>();
    private final Map<String, String> copies = new TreeMap<>();
    private final List<String> redirects = new ArrayList<>();

    // The settings a database H2 stands in for inside the application is given, from its setting names
    interface InProcess {
        Map<String, String> settingsFor(ExternalSystem system, List<String> names);
    }

    TestSettings add(final ExternalSystem system, final Map<String, String> held) throws IOException {
        final List<String> names = new ArrayList<>(held.keySet());
        final String why = whyNot(system, names);
        if (why != null) {
            notWritten.add(why);
        } else if (IN_PROCESS.equals(system.getApproach())) {
            put(system, inProcess.settingsFor(system, names));
        } else {
            put(system, RedirectedSettings.isNeeded(system, held) ? redirected(system, held)
                    : driverSettings(system, names));
        }
        return this;
    }

    // The settings with the stand-in's own host, and its redirect lines added to the component's resources
    private Map<String, String> redirected(final ExternalSystem system, final Map<String, String> held)
            throws IOException {
        redirects.addAll(RedirectedSettings.lines(system, schemaOf(system), stubsOf(system)));
        copies.put(layout.resources() + RedirectedSettings.FILE, String.join("\n", redirects) + "\n");
        return RedirectedSettings.settings(system, held);
    }

    Map<String, String[]> settings() {
        return written;
    }

    List<String> rows() {
        return notWritten;
    }

    // Whether a stand-in database is made by a changelog fixture, which Liquibase runs before the application starts
    boolean migrates() {
        return written.keySet().stream().anyMatch(name -> name.startsWith(ChangelogsSource.PREFIX));
    }

    // The text of each file the settings name, by its path from the project's folder: each system's procedure stubs,
    // and the agent's redirects
    Map<String, String> files() {
        return copies;
    }

    // Each file the settings name, each system's procedure stubs and the agent's redirects, written by its path from
    // the folder given, with a console row each
    List<String> writtenInto(final File base) throws IOException {
        final List<String> rows = new ArrayList<>();
        for (final Map.Entry<String, String> file : copies.entrySet()) {
            rows.add(IntoProject.write(new File(base, file.getKey()), file.getValue()));
        }
        return rows;
    }

    // A console row saying why the component can't stand in for the system, or null if it can
    private static String whyNot(final ExternalSystem system, final List<String> names) {
        final String approach = system.getApproach();
        if ("keep-refused".equals(approach)) {
            return "[!] " + system.getId() + " is kept refused: run the component under the agent, or its calls go"
                    + " through";
        }
        if (!IN_PROCESS.equals(approach) && !IN_DIALECT.equals(approach)) {
            return "[-] " + system.getId() + ": " + approach + " isn't written into the component yet";
        }
        return names.isEmpty() ? "[-] " + system.getId() + ": no setting holds its address, so it needs a stand-in bean"
                : null;
    }

    private void put(final ExternalSystem system, final Map<String, String> each) {
        final String why = "stands in for " + system.getId() + " (" + system.getApproach() + ")";
        each.forEach((name, value) -> written.put(name, new String[] {value, why}));
    }

    private Map<String, String> driverSettings(final ExternalSystem system, final List<String> names)
            throws IOException {
        final boolean hasSchema = schemaOf(system) != null;
        final String url = "jdbc:airgap:" + Dialects.of(system) + ":" + system.getId() + stubsOf(system);
        final Map<String, String> each = new TreeMap<>();
        names.forEach(name -> each.putAll(DriverSettings.forName(name, url, hasSchema)));
        if (hasSchema) {
            each.put(ChangelogsSource.PREFIX + system.getId(), url);
        }
        each.putAll(system.getAlso());
        return each;
    }

    // The URL's stubs part, naming a copy of the system's procedure stubs in the test resources, or nothing if it has
    // none
    private String stubsOf(final ExternalSystem system) throws IOException {
        final File stubs = ProcedureStubs.write(root, folder, system);
        if (stubs == null) {
            return "";
        }
        final String copy = layout.resources() + "airgap-stubs/" + system.getId() + ".txt";
        copies.put(copy, TextFiles.read(stubs));
        return ";stubs=" + layout.folder() + copy;
    }

    // The kept schema's path from the project's folder, where the component runs, or null if the project keeps none
    private String schemaOf(final ExternalSystem system) {
        final File schema = new File(root, SchemaFiles.KEPT + "/" + system.getId() + ".sql");
        if (!schema.isFile() && !system.isInferringSchema()) {
            return null;
        }
        return project.getAbsoluteFile().toPath().relativize(schema.getAbsoluteFile().toPath()).toString()
                .replace(File.separatorChar, '/');
    }
}
