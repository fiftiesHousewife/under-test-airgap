package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.GroupingPaths;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.MethodNames;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.Outcomes;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.Subject;
import io.github.fiftieshousewife.airgap.localstart.files.JsonLines;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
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
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The explorer's behaviours as RestAssured tests of the application started through {@code <Application>ForTesting},
 * in the sub-package {@code behaviours} of the application's own: a class for each operation, named for it, in a
 * package for its group, {@code orders.PlaceAnOrderTest} (see Subject); in it a test for each outcome, the first
 * behaviour that had it, in the order the explorer sent them, each named for the outcome (see MethodNames); and the
 * class {@code Requests} they send with. A source's path starts {@link #JAVA}, a
 * fixture's {@link #RESOURCES}, before the folders of the tests' package; the data the tests load, as the explorer met
 * it, is under {@code resources/airgap/data}.
 */
public final class BehaviourTests {

    public static final String JAVA = "java/";
    public static final String RESOURCES = "resources/";
    static final String SET_UP = "set_up";
    static final String SET_UP_SHOWN = "set_up_shown";
    static final String TEST_NAME = "test_name";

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
        final List<?> explored = behavioursIn(behaviours);
        final Setups setups = new Setups(explored);
        final Map<String, List<Map<?, ?>>> grouped = grouped(explored, setups);
        final Map<String, String> sources = new LinkedHashMap<>();
        if (grouped.isEmpty()) {
            return sources;
        }
        final String folder = TestClass.packageOf(main).replace('.', '/');
        final String prefix = JAVA + (folder.isEmpty() ? "" : folder + "/");
        supportFiles(main, settings).forEach((name, source) -> sources.put(prefix + name + ".java", source));
        final File kept = behaviours.getAbsoluteFile().getParentFile();
        final List<String> start = JsonLines.texts(DataFiles.startLogIn(kept), "data");
        sources.putAll(startingData(main, setups, start));
        final ClassFiles files = new ClassFiles(main);
        grouped.forEach((words, each) -> files.of(words, each)
                .forEach((name, source) -> sources.put(prefix + name.replace('.', '/') + ".java", source)));
        sources.putAll(DataFiles.of(kept, grouped.values(), start));
        return sources;
    }

    // The setup's fixture, with each table's state at the explorer's start, and a test for each table's start
    private static Map<String, String> startingData(final String main, final Setups setups, final List<String> start) {
        final String folder = TestClass.packageOf(main).replace('.', '/');
        final String prefix = folder.isEmpty() ? "" : folder + "/";
        final Map<String, String> files = new LinkedHashMap<>();
        files.put(RESOURCES + prefix + SetupType.FIXTURE, SetupType.fixtureOf(setups, start));
        if (!start.isEmpty()) {
            files.put(JAVA + prefix + StartingDataType.NAME + ".java", StartingDataType.of(main, start).toString());
        }
        return files;
    }

    // Each behaviour under what it tests (see Subject), in the order sent, with the requests it sends first (see
    // Setups) and its test's name, unique in the class; only the first of each outcome (see Outcomes#key) is kept, and
    // none that sent a page template's text (see Unrendered)
    private static Map<String, List<Map<?, ?>>> grouped(final List<?> each, final Setups setups) {
        final Map<String, List<Map<?, ?>>> bySubject = new LinkedHashMap<>();
        final Map<String, MethodNames> names = new LinkedHashMap<>();
        final Set<String> outcomes = new HashSet<>();
        final GroupingPaths paths = GroupingPaths.of(each.stream().map(one -> Values.text((Map<?, ?>) one, "address",
                "/")).collect(Collectors.toList()));
        for (int at = 0; at < each.size(); at++) {
            final Map<Object, Object> one = new LinkedHashMap<>((Map<?, ?>) each.get(at));
            final String path = paths.of(Values.text(one, "address", "/"));
            final String subject = Subject.of(one, path);
            if (!Unrendered.holdsTemplateText(one) && outcomes.add(subject + " " + Outcomes.key(one))) {
                setups.addTo(one, at);
                one.put(TEST_NAME, names.computeIfAbsent(subject, named -> new MethodNames()).of(one, path));
                bySubject.computeIfAbsent(subject, named -> new ArrayList<>()).add(one);
            }
        }
        return bySubject;
    }

    // The classes the tests send with, by name
    private static Map<String, String> supportFiles(final String main, final String settings) {
        final Map<String, String> files = new LinkedHashMap<>();
        files.put(RequestsType.NAME, TestClass.requests(main).toString());
        files.put(EndedType.NAME, TestClass.ended(main).toString());
        files.put(SetupType.NAME, TestClass.setup(main).toString());
        files.put(GivenType.NAME, TestClass.given(main, settings).toString());
        return files;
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
