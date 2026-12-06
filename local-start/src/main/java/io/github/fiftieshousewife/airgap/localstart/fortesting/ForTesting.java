package io.github.fiftieshousewife.airgap.localstart.fortesting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.classpath.ClassPathResources;
import io.github.fiftieshousewife.airgap.localstart.classpath.Places;
import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.files.PropertiesText;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import lombok.Builder;

/**
 * The component written for testing, once local start has finished: {@code <Application>ForTesting} in
 * {@code src/test/java}, which launches a Spring Boot application with a setting standing in for each database,
 * from {@code src/test/resources/airgap-for-testing.properties}; and the
 * explorer's behaviours as Playwright tests that launch it, {@code ApplicationBehavioursTest}. With
 * {@code automatic} set to apply, they go into the project, beside a file of its own rather than over it; otherwise
 * into {@code for-testing/} in local start's folder, for a person to copy.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The start's own command and the build's root")
@Builder
public final class ForTesting {

    private static final String BEHAVIOURS = "ApplicationBehavioursTest.java";
    private static final String HEADING = "Written by airgap's local start for the component written for testing:"
            + " each setting stands in for a system the application reached.";

    private final LocalStartSettings settings;
    private final File root;
    private final File project;
    private final File folder;
    private final List<String> command;
    private final boolean apply;
    private final Map<String, String> environment;
    private final BiFunction<ExternalSystem, List<String>, Map<String, String>> inProcess;
    private final BehaviourTests behaviourTests;

    /** The source of the explorer's behaviours as tests that launch the application through this component. */
    public interface BehaviourTests {
        /**
         * @param main the application's main class
         * @return the test class's source, in the main class's package, or null if there are no behaviours
         * @throws IOException if the behaviours can't be read
         */
        String sourceFor(String main) throws IOException;
    }

    /**
     * @return a console row for each file written, and for each system it can't stand in for yet
     * @throws IOException if the application's settings can't be read, or a file can't be written
     */
    public List<String> write() throws IOException {
        final String main = command == null ? null : Places.mainClass(command);
        final List<Resource> files = springSettings(main);
        if (files.isEmpty()) {
            return Collections.singletonList("[-] no component written for testing: it is written for a Spring Boot"
                    + " application started by its main class");
        }
        final File runsIn = runsIn();
        final TestSettings standing = TestSettings.builder().root(root).project(runsIn).folder(folder)
                .inProcess(inProcess::apply).build();
        for (final ExternalSystem system : settings.getSystems()) {
            standing.add(system, SettingHolding.of(system, files, environment));
        }
        return written(apply ? runsIn : new File(folder, "for-testing"), main, standing);
    }

    // The project's folder, where the component runs: the module's, else the build's root
    private File runsIn() {
        return project == null ? root : project;
    }

    // The application's Spring settings files, or none if the start names no main class
    private List<Resource> springSettings(final String main) throws IOException {
        return main == null ? Collections.<Resource>emptyList()
                : ClassPathResources.of(Places.of(command, root), SettingHolding::isSpringSettings);
    }

    // The folders of the main class's package, ending in a slash, or nothing for the default package
    private static String packagePath(final String main) {
        final int dot = main.lastIndexOf('.');
        return dot < 0 ? "" : main.substring(0, dot + 1).replace('.', '/');
    }

    private List<String> written(final File base, final String main, final TestSettings standing)
            throws IOException {
        final List<String> rows = new ArrayList<>();
        rows.add(IntoProject.write(new File(base, "src/test/java/" + main.replace('.', '/') + ForTestingSource.SUFFIX
                + ".java"), ForTestingSource.of(main, settings.getArguments())));
        rows.add(IntoProject.write(new File(base, "src/test/resources/" + ForTestingSource.STAND_INS),
                PropertiesText.of(HEADING, standing.settings())));
        final String tests = behaviourTests == null ? null : behaviourTests.sourceFor(main);
        if (tests != null) {
            rows.add(IntoProject.write(new File(base, "src/test/java/" + packagePath(main) + BEHAVIOURS), tests));
        }
        for (final Map.Entry<String, String> file : standing.files().entrySet()) {
            rows.add(IntoProject.write(new File(base, file.getKey()), file.getValue()));
        }
        rows.addAll(standing.rows());
        final List<String> needed = TestDependencies.neededBy(standing.settings().values(), tests != null);
        if (!needed.isEmpty()) {
            rows.add(BuildFile.add(runsIn(), needed, base));
        }
        return rows;
    }
}
