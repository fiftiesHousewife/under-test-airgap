package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.accepting.Acceptance;
import io.github.fiftieshousewife.airgap.localstart.accepting.Relaunch;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.BehaviourTests;
import io.github.fiftieshousewife.airgap.localstart.explore.Explorer;
import io.github.fiftieshousewife.airgap.localstart.fortesting.ForTesting;
import io.github.fiftieshousewife.airgap.localstart.fortesting.RedirectedArguments;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.localstart.secondstart.SecondStart;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import lombok.Builder;

// Once local start is done: what it built accepted, with automatic set to apply; the component written for testing;
// with the explorer's behaviours as its tests; each a row of the console's ending, under a line saying what the loop
// made, with paths below the build's root.
@Builder
final class Afterwards {

    private final LocalStartSettings settings;
    private final File root;
    private final File folder;
    private final Relaunch relaunch;
    private final StartOnly startOnly;
    private final List<String> command;
    private final File project;
    private final Map<String, String> environment;

    // The application started alone, with arguments after the start's own, keeping each table as it starts
    interface StartOnly {
        void run(List<String> arguments) throws IOException, InterruptedException;
    }

    List<String> rows(final Outcome ended) throws IOException, InterruptedException {
        final List<String> rows = new ArrayList<>(ended.endingRows());
        if (!ended.isFinished()) {
            return rows;
        }
        final boolean apply = "apply".equals(settings.getAutomatic());
        final List<String> made = new ArrayList<>(apply ? Acceptance.builder().root(root).project(project)
                .folder(folder).relaunch(relaunch).build().accept() : Collections.<String>emptyList());
        rows.addAll(secondStart());
        made.addAll(ForTesting.builder().settings(withTheChosen()).root(root).project(project).folder(folder)
                .command(command).apply(apply).environment(startsEnvironment()).inProcess(this::inProcess)
                .behaviourTests(this::launchingTests).build()
                .write());
        rows.add("");
        rows.add("The local loop made, in " + root + ":");
        made.forEach(row -> rows.add(row.replace(root.getAbsolutePath() + File.separator, "")));
        return rows;
    }

    // With the explorer, the application started once more, alone, given the settings its tests give it
    private List<String> secondStart() throws IOException, InterruptedException {
        if (settings.getExplore() == null || startOnly == null) {
            return Collections.emptyList();
        }
        final List<String> arguments = RedirectedArguments.of(withTheChosen(),
                RedirectedArguments.springSettings(command, root), startsEnvironment());
        return SecondStart.after(folder, () -> startOnly.run(arguments));
    }

    // The settings with the systems the loop chose as it went, kept in the chosen systems' file, so they stand in for
    // the tests too
    private LocalStartSettings withTheChosen() throws IOException {
        return settings.withChosen(LocalStartSettings.read(root).getSystems());
    }

    // The settings an in-process H2 database is given, as local start gave them
    private Map<String, String> inProcess(final ExternalSystem system, final List<String> names) {
        final String value = new StandInValues(settings.getApproachValues(), ignored -> null)
                .valueFor(system, "database");
        return value == null ? Collections.<String, String>emptyMap()
                : StandInValues.settingsFor(system, names, value);
    }

    // The explorer's behaviours as tests of the application launched through ForTesting, or none
    private Map<String, String> launchingTests(final String main) throws IOException {
        if (settings.getExplore() == null) {
            return Collections.emptyMap();
        }
        return BehaviourTests.launching(new File(folder, Explorer.BEHAVIOURS), main, project.toPath().toAbsolutePath()
                .relativize(new File(root, LocalStartSettings.FILE).toPath().toAbsolutePath()).toString()
                .replace(File.separatorChar, '/'));
    }

    // The start's environment: this JVM's, with what the start's task sets over it
    private Map<String, String> startsEnvironment() {
        final Map<String, String> all = new HashMap<>(System.getenv());
        all.putAll(environment == null ? Collections.<String, String>emptyMap() : environment);
        return all;
    }
}
