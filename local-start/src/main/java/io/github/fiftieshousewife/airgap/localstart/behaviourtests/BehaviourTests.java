package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.localstart.behaviourtests.code.LoginValues;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.GroupingPaths;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.Outcomes;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.ServerErrorTests;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.Subject;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.written.RowsWritten;
import io.github.fiftieshousewife.airgap.localstart.secondstart.StartChecks;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The explorer's behaviours as RestAssured tests of the application started through {@code <Application>ForTesting}, in
 * the sub-package {@code behaviours} of the application's own: a class for each operation, named for it, in a package
 * for its group, {@code orders.PlaceAnOrderTest} (see Subject); in it a test for each distinct success, the first
 * behaviour that had it, in the order the explorer sent them, each named for what it did (see TestNames); and the
 * shared classes they extend and send with (see SupportFiles). A source's path starts {@link #JAVA}, a fixture's {@link
 * #RESOURCES}, before the folders of the tests' package; the data the tests load is under resources/airgap/data.
 */
public final class BehaviourTests {

    public static final String JAVA = "java/";
    public static final String RESOURCES = "resources/";
    static final String SET_UP = "set_up";
    static final String SET_UP_NAMES = "set_up_names";
    static final String TEST_NAME = "test_name";
    static final String DISPLAY_NAME = "display_name";
    static final String GROUPED_PATH = "grouped_path";

    private BehaviourTests() {
    }

    /**
     * @param behaviours the explorer's behaviours file
     * @param main the application's main class, beside which {@code <Application>ForTesting} is
     * @param settings the loop's settings file, from the folder the tests run in, whose explore settings give the
     *     tests' headers and given values when they run
     * @return each file's path and its text: a source under {@link #JAVA}, such as
     *     {@code java/org/example/behaviours/orders/PlaceAnOrderTest.java}, and the fixture of the requests
     *     tests send first under {@link #RESOURCES}; nothing if there were no behaviours
     * @throws IOException if the behaviours can't be read
     */
    public static Map<String, String> launching(final File behaviours, final String main, final String settings)
            throws IOException {
        final File kept = behaviours.getAbsoluteFile().getParentFile();
        final List<?> explored = LoginValues.in(behavioursIn(behaviours), LoginValues.readIn(kept));
        final Setups setups = new Setups(explored).withLoginIn(kept);
        final Map<String, List<Map<?, ?>>> grouped = grouped(explored, setups, SchemaStates.of(kept, explored));
        withRowsWritten(grouped, kept);
        final Map<String, String> sources = new LinkedHashMap<>();
        if (grouped.isEmpty()) {
            return sources;
        }
        grouped.putAll(DocumentMismatchTests.of(kept, grouped));
        final String prefix = JAVA + folderOf(main);
        final List<String> start = StartChecks.checkedIn(kept);
        sources.putAll(startingData(main, setups, start));
        sources.putAll(testClasses(main, grouped));
        SupportFiles.of(main, settings, setups).forEach((name, source) -> sources.put(prefix + name + ".java", source));
        SupportFiles.unused(sources.values()).forEach(name -> sources.remove(prefix + name + ".java"));
        sources.putAll(DataFiles.of(kept, grouped.values(), start));
        return sources;
    }

    // Each behaviour's rows written, a table by its name alone when the run opened one database, then its test's name
    private static void withRowsWritten(final Map<String, List<Map<?, ?>>> tests, final File kept) throws IOException {
        RowsWritten.addTo(tests.values(), kept, RowsAfter.KEY);
        RowsWritten.namedByTableAlone(tests.values(), StartChecks.openedIn(kept));
        tests.values().forEach(TestNames::addTo);
    }

    // Each test class, and the fixture beside it of the data its tests met
    private static Map<String, String> testClasses(final String main, final Map<String, List<Map<?, ?>>> grouped) {
        final Map<String, String> sources = new LinkedHashMap<>();
        final ClassFiles files = new ClassFiles(main);
        grouped.forEach((words, each) -> files.of(words, each).forEach((name, tests) -> {
            final String path = folderOf(main) + name.replace('.', '/');
            sources.put(JAVA + path + ".java", TestClass.of(main, name, tests).toString());
            final String fixture = ClassFiles.fixtureOf(tests);
            if (!fixture.isEmpty()) {
                sources.put(RESOURCES + path + ".json", fixture);
            }
        }));
        return sources;
    }

    // The application's package as a folder, with a slash after it; none for the default package
    private static String folderOf(final String main) {
        final String folder = TestClass.packageOf(main).replace('.', '/');
        return folder.isEmpty() ? "" : folder + "/";
    }

    // The setup's fixture, with each table's state at the explorer's start, and a test for each table's start
    private static Map<String, String> startingData(final String main, final Setups setups, final List<String> start) {
        final String folder = TestClass.packageOf(main).replace('.', '/');
        final String prefix = folder.isEmpty() ? "" : folder + "/";
        final Map<String, String> files = new LinkedHashMap<>();
        files.put(RESOURCES + prefix + SetupType.FIXTURE, SetupType.fixtureOf(setups, start));
        if (!start.isEmpty()) {
            files.put(JAVA + prefix + StartingDataType.NAME + ".java", StartingDataType.of(main).toString());
        }
        return files;
    }

    // Each success, and each server error the application caused, under its class (see ServerErrorTests), in the order
    // sent, with the requests it sends first (see Setups) and its test's name; only the first of each outcome (see
    // Outcomes#key), and none that sent a page template's text or left a part of its path in braces (see Unrendered)
    private static Map<String, List<Map<?, ?>>> grouped(final List<?> each, final Setups setups,
            final SchemaStates schema) {
        final Map<String, List<Map<?, ?>>> bySubject = new LinkedHashMap<>();
        final Set<String> met = new HashSet<>();
        final GroupingPaths paths = GroupingPaths.of(each.stream().map(one -> Values.text((Map<?, ?>) one,
                "address", "/")).collect(Collectors.toList()));
        for (int at = 0; at < each.size(); at++) {
            final Map<Object, Object> one = new LinkedHashMap<>((Map<?, ?>) each.get(at));
            final String path = paths.of(Values.text(one, "address", "/"));
            final Optional<String> kept = ServerErrorTests.classOf(one, Subject.of(one, path));
            if (kept.isPresent() && Unrendered.isFilledIn(one) && met.add(kept.get() + " " + Outcomes.key(one))) {
                setups.addTo(one, at);
                one.put(RowsAfter.KEY, RowsAfter.of(each, at));
                one.put(GROUPED_PATH, path);
                schema.keptWhereMet(one);
                bySubject.computeIfAbsent(kept.get(), ignoredNamed -> new ArrayList<>()).add(one);
            }
        }
        return ServerErrorTests.markAll(bySubject);
    }

    // Every behaviour kept, in the order sent, so a token's place in that order finds its request
    private static List<?> behavioursIn(final File behaviours) throws IOException {
        if (!behaviours.isFile()) {
            return Collections.emptyList();
        }
        return Values.list(Values.object(JsonText.parse(TextFiles.read(behaviours)), behaviours.getName()),
                "behaviours");
    }
}
