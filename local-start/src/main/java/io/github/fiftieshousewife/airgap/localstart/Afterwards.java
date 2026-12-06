package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.accepting.Acceptance;
import io.github.fiftieshousewife.airgap.localstart.accepting.Relaunch;
import io.github.fiftieshousewife.airgap.localstart.explore.Explorer;
import io.github.fiftieshousewife.airgap.localstart.fortesting.ForTesting;
import io.github.fiftieshousewife.airgap.localstart.playwright.PlaywrightTests;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import lombok.Builder;

// Once local start is done: what it built accepted, with automatic set to apply; the component written for testing;
// and the explorer's behaviours written as Playwright tests; each a row of the console's ending.
@Builder
final class Afterwards {

    private final LocalStartSettings settings;
    private final File root;
    private final File folder;
    private final Relaunch relaunch;
    private final List<String> command;
    private final File project;
    private final Map<String, String> environment;

    List<String> rows(final Outcome ended) throws IOException, InterruptedException {
        final List<String> rows = new ArrayList<>(ended.endingRows());
        if (!ended.isFinished()) {
            return rows;
        }
        final boolean apply = "apply".equals(settings.getAutomatic());
        if (apply) {
            rows.addAll(Acceptance.builder().root(root).folder(folder).relaunch(relaunch).build().accept());
        }
        rows.addAll(ForTesting.builder().settings(settings).root(root).project(project).folder(folder)
                .command(command).apply(apply).environment(startsEnvironment()).inProcess(this::inProcess)
                .behaviourTests(this::launchingTests).build()
                .write());
        final File tests = playwrightTests();
        if (tests != null) {
            rows.add("[+] wrote the explorer's behaviours as Playwright tests, in " + tests);
        }
        return rows;
    }

    // The settings an in-process H2 database is given, as local start gave them
    private Map<String, String> inProcess(final ExternalSystem system, final List<String> names) {
        final String value = new StandInValues(settings.getApproachValues(), id -> null).valueFor(system, "database");
        return value == null ? Collections.<String, String>emptyMap()
                : StandInValues.settingsFor(system, names, value);
    }

    // The explorer's behaviours as Playwright tests that launch the application through ForTesting, or null
    private String launchingTests(final String main) throws IOException {
        if (settings.getExplore() == null || settings.getExplore().getBase() == null) {
            return null;
        }
        return PlaywrightTests.launching(new File(folder, Explorer.BEHAVIOURS),
                settings.getExplore().getBase().toString(), main);
    }

    // The explorer's behaviours as Playwright tests, or null if the settings name no address to explore
    private File playwrightTests() throws IOException {
        if (settings.getExplore() == null || settings.getExplore().getBase() == null) {
            return null;
        }
        return PlaywrightTests.write(new File(folder, Explorer.BEHAVIOURS), settings.getExplore().getBase().toString(),
                new File(folder, "playwright"));
    }

    // The start's environment: this JVM's, with what the start's task sets over it
    private Map<String, String> startsEnvironment() {
        final Map<String, String> all = new HashMap<>(System.getenv());
        all.putAll(environment == null ? Collections.<String, String>emptyMap() : environment);
        return all;
    }
}
