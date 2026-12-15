package io.github.fiftieshousewife.airgap.localstart.fortesting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.classpath.Places;
import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.files.PropertiesText;
import io.github.fiftieshousewife.airgap.localstart.fortesting.applicationsettings.SettingHolding;
import io.github.fiftieshousewife.airgap.localstart.fortesting.buildfiles.BuildFile;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.localstart.settings.CachesOff;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import lombok.Builder;

/**
 * The component written for testing, once local start has finished: {@code <Application>ForTesting}, which launches
 * a Spring Boot application with a setting standing in for each database, from
 * {@code airgap-for-testing.properties}; and the explorer's behaviours as tests that launch it. With Gradle they are
 * generated into {@link #GENERATED}, which the airgap plugin compiles and runs as a source set of its own, until they
 * are adopted into {@link #ADOPTED}. With Maven they go into {@code src/test}, with {@code automatic} set to apply,
 * or else into {@code for-testing/} in local start's folder, for a person to copy.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The start's own command and the build's root")
@Builder
public final class ForTesting {

    public static final String GENERATED = "build/generated/airgap/characterization-tests";
    public static final String ADOPTED = "src/characterization-tests";
    public static final String DEPENDENCIES = "dependencies.txt";
    private static final String HEADING = "Written by airgap's local start for the component written for testing:"
            + " each setting stands in for a system the application reached.";

    private final LocalStartSettings settings;
    private final File root;
    private final File project;
    private final File folder;
    private final List<String> command;
    private final boolean apply;
    @Builder.Default
    private final Map<String, String> environment = Collections.emptyMap();
    private final BiFunction<ExternalSystem, List<String>, Map<String, String>> inProcess;
    private final BehaviourTests behaviourTests;

    /** The source of the explorer's behaviours as tests that launch the application through this component. */
    public interface BehaviourTests {
        /**
         * @param main the application's main class
         * @return each file's path, under java/ for a source or resources/ for a fixture, and its text; nothing if
         *     there are no behaviours
         * @throws IOException if the behaviours can't be read
         */
        Map<String, String> sourcesFor(String main) throws IOException;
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
        if (new File(runsIn(), ADOPTED).isDirectory()) {
            return AdoptedFixtures.written(new SchemaFiles(root, project, folder), settings.getSystems(),
                    new File(runsIn(), ADOPTED + "/resources"));
        }
        final Layout layout = Layout.of(runsIn());
        final TestSettings standing = TestSettings.builder().fixtures(Fixtures.of(root, project)).folder(folder)
                .layout(layout).inProcess(inProcess::apply).rules(new ProjectRules(root, runsIn())).build();
        for (final ExternalSystem system : settings.getSystems()) {
            standing.add(system, SettingHolding.of(system, files, environment));
        }
        return written(layout, main, standing);
    }

    // Where the layout's folder is: in the project, unless it is the project's own sources and they aren't applied
    private File baseOf(final Layout layout) {
        final boolean inProject = !layout.folder().isEmpty() || apply;
        return inProject ? new File(runsIn(), layout.folder()) : new File(folder, "for-testing");
    }

    // The project's folder, where the component runs: the module's, else the build's root
    private File runsIn() {
        return project == null ? root : project;
    }

    // The application's Spring settings files, or none if the start names no main class
    private List<Resource> springSettings(final String main) throws IOException {
        return main == null ? Collections.<Resource>emptyList() : RedirectedArguments.springSettings(command, root);
    }

    private List<String> written(final Layout layout, final String main, final TestSettings standing)
            throws IOException {
        final File base = IntoProject.emptiedIfGenerated(baseOf(layout));
        final List<String> rows = componentWritten(layout, main, standing);
        final Map<String, String> tests = behaviourTests == null || !standing.standsInForAll()
                ? Collections.<String, String>emptyMap() : behaviourTests.sourcesFor(main);
        rows.addAll(IntoProject.summed(IntoProject.written(base, tests, layout::place), "tests", base));
        rows.addAll(IntoProject.written(base, standing.files(), UnaryOperator.identity()));
        rows.addAll(IntoProject.written(base, DatabaseNames.fileFor(folder, settings.getSystems(), layout),
                UnaryOperator.identity()));
        rows.addAll(ChangelogFixtures.written(new SchemaFiles(root, project, folder), settings.getSystems(),
                new File(base, layout.resources())));
        rows.addAll(standing.rows());
        rows.addAll(buildFileRows(layout, base, TestDependencies.neededBy(standing.settings().values(),
                tests.keySet(), standing.migrates())));
        return rows;
    }

    // The component itself and its stand-in settings, with a console row each
    private List<String> componentWritten(final Layout layout, final String main, final TestSettings standing)
            throws IOException {
        final File base = baseOf(layout);
        final List<String> rows = new ArrayList<>();
        for (final Map.Entry<String, String> source
                : ForTestingSource.files(main, settings.getArguments(), standing.settings().keySet()).entrySet()) {
            rows.add(IntoProject.write(new File(base, layout.java() + source.getKey()), source.getValue()));
        }
        rows.add(IntoProject.write(new File(base, layout.resources() + ForTestingSource.STAND_INS),
                PropertiesText.of(HEADING, CachesOff.addedTo(standing.settings()))));
        rows.add(StartedType.writtenInto(new File(base, layout.resources()), main));
        return rows;
    }

    // The test dependencies: listed beside the component for the airgap plugin to add, or with Maven, added to its
    // build file or proposed beside the files written
    private List<String> buildFileRows(final Layout layout, final File base, final List<String> needed)
            throws IOException {
        if (!layout.proposesBuildFile()) {
            return Collections.singletonList(IntoProject.write(new File(base, DEPENDENCIES),
                    String.join("\n", needed) + "\n"));
        }
        return needed.isEmpty() ? Collections.<String>emptyList()
                : Collections.singletonList(BuildFile.add(runsIn(), needed, base));
    }
}
