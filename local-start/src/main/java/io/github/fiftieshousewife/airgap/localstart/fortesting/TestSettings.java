package io.github.fiftieshousewife.airgap.localstart.fortesting;

import io.github.fiftieshousewife.airgap.localstart.databases.ProcedureStubs;
import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.fortesting.applicationsettings.RedirectedSettings;
import io.github.fiftieshousewife.airgap.localstart.settings.Dialects;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;

// The settings that stand in for each system in a component written for testing, each with why, and a row for each
// system they can't stand in for yet, with no tests written if the application would reach it. A database H2 stood in
// for inside the application keeps local start's value; one H2 stood in for in its dialect gets airgap's driver, with
// the project's own rules, and its schema from a changelog fixture, run with Liquibase before the application starts.
@Builder
final class TestSettings {

    private static final String IN_PROCESS = "in-process-server";
    private static final String IN_DIALECT = "h2-in-dialect";

    private final Fixtures fixtures;
    private final File folder;
    @Builder.Default
    private final Layout layout = Layout.GENERATED;
    private final InProcess inProcess;
    private final ProjectRules rules;
    private final Map<String, String[]> written = new TreeMap<>();
    private final List<String> notWritten = new ArrayList<>();
    private final List<String> notStoodInFor = new ArrayList<>();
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
            Stream.of(system).filter(each -> !each.isKeptRefused()).forEach(each -> notStoodInFor.add(each.getId()));
        } else if (IN_PROCESS.equals(system.getApproach())) {
            put(system, inProcess.settingsFor(system, names));
        } else {
            put(system, RedirectedSettings.isNeeded(system, held) ? redirected(system, held)
                    : driverSettings(system, names));
        }
        return this;
    }

    // The settings with the stand-in's own host, and the loop's redirect lines in the component's resources; with a
    // changelog fixture, every connection goes to the database Liquibase made from it, else each database is its own
    private Map<String, String> redirected(final ExternalSystem system, final Map<String, String> held)
            throws IOException {
        redirects.addAll(RedirectedSettings.lines(system, hasSchema(system), stubsOf(system)));
        copies.put(layout.resources() + RedirectedSettings.FILE, String.join("\n", redirects) + "\n");
        final Map<String, String> settings = RedirectedSettings.settings(system, held);
        if (hasSchema(system)) {
            settings.put(ChangelogsSource.PREFIX + system.getId(), "jdbc:airgap:" + Dialects.of(system) + ":"
                    + system.getId());
        }
        return settings;
    }

    Map<String, String[]> settings() {
        return written;
    }

    // Whether the application under test reaches no system but one kept refused, so its tests can be written
    boolean standsInForAll() {
        return notStoodInFor.isEmpty();
    }

    // A row for each system the settings can't stand in for, and one saying no tests are written if one is reached
    List<String> rows() {
        final Stream<String> reached = Stream.of(String.join(", ", notStoodInFor)).filter(ids -> !ids.isEmpty());
        return Stream.concat(notWritten.stream(), reached.map(ids -> "[-] no tests written: the application under test"
                + " would reach " + ids)).collect(Collectors.toList());
    }

    // Whether Liquibase makes a stand-in database from its changelog fixture before the application starts
    boolean migrates() {
        return written.keySet().stream().anyMatch(name -> name.startsWith(ChangelogsSource.PREFIX));
    }

    // The text of each file the settings name, by its path from the project's folder: each system's procedure stubs
    // and the agent's redirects
    Map<String, String> files() {
        return copies;
    }

    // A console row saying why the component can't stand in for the system, or null if it can
    private static String whyNot(final ExternalSystem system, final List<String> names) {
        if (system.isKeptRefused()) {
            return "[!] " + system.getId() + " is kept refused: run the component under the agent, or its calls go"
                    + " through";
        }
        if (!IN_PROCESS.equals(system.getApproach()) && !IN_DIALECT.equals(system.getApproach())) {
            return "[-] " + system.getId() + ": " + system.getApproach() + " isn't written into the component yet";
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
        final boolean hasSchema = hasSchema(system);
        final String stubs = stubsOf(system);
        final String url = "jdbc:airgap:" + Dialects.of(system) + ":" + system.getId()
                + (stubs == null ? "" : ";stubs=classpath:" + stubs) + ProjectRules.option(rules, Dialects.of(system));
        final Map<String, String> each = new TreeMap<>();
        names.forEach(name -> each.putAll(DriverSettings.forName(name, url, hasSchema)));
        if (hasSchema) {
            each.put(ChangelogsSource.PREFIX + system.getId(), url);
        }
        each.putAll(system.getAlso());
        return each;
    }

    // The system's procedure stubs as a fixture, airgap/<system>/stubs.txt, by its class path; null if it has none
    private String stubsOf(final ExternalSystem system) throws IOException {
        final File stubs = ProcedureStubs.write(fixtures, folder, system);
        if (stubs == null) {
            return null;
        }
        final String fixture = ChangelogFixtures.FOLDER + system.getId() + "/stubs.txt";
        copies.put(layout.resources() + fixture, TextFiles.read(stubs));
        return fixture;
    }

    // Whether the project keeps the system's schema, or the loop infers it
    private boolean hasSchema(final ExternalSystem system) {
        return system.isInferringSchema() || fixtures.schema(system.getId()).isFile();
    }
}
