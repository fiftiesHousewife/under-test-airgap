package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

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
 * fixture's {@link #RESOURCES}, before the folders of the tests' package.
 */
public final class BehaviourTests {

    public static final String JAVA = "java/";
    public static final String RESOURCES = "resources/";
    static final String EXPLORED_AT = "explored_at";
    static final String TEST_NAME = "test_name";

    private BehaviourTests() {
    }

    /**
     * @param behaviours the explorer's behaviours file
     * @param main the application's main class, beside which {@code <Application>ForTesting} is
     * @param settings the loop's settings file, from the folder the tests run in, whose explore settings give the
     *     tests' headers and given values when they run
     * @return each file's path and its text: a source under {@link #JAVA}, such as
     *     {@code java/org/example/behaviours/orders/PlaceAnOrderTest.java}, and the fixture of the explorer's
     *     requests under {@link #RESOURCES}; nothing if there were no behaviours
     * @throws IOException if the behaviours can't be read
     */
    public static Map<String, String> launching(final File behaviours, final String main, final String settings)
            throws IOException {
        final List<?> explored = behavioursIn(behaviours);
        final Map<String, List<Map<?, ?>>> grouped = grouped(explored);
        final Map<String, String> sources = new LinkedHashMap<>();
        if (grouped.isEmpty()) {
            return sources;
        }
        final String folder = TestClass.packageOf(main).replace('.', '/');
        final String prefix = JAVA + (folder.isEmpty() ? "" : folder + "/");
        sources.put(prefix + RequestsType.NAME + ".java", TestClass.requests(main).toString());
        sources.put(prefix + EndedType.NAME + ".java", TestClass.ended(main).toString());
        sources.put(prefix + ExploredType.NAME + ".java", TestClass.explored(main).toString());
        sources.put(prefix + GivenType.NAME + ".java", TestClass.given(main, settings).toString());
        sources.put(RESOURCES + (folder.isEmpty() ? "" : folder + "/") + ExploredType.FIXTURE,
                ExploredType.fixtureOf(explored));
        final ClassFiles files = new ClassFiles(main);
        grouped.forEach((words, each) -> files.of(words, each)
                .forEach((name, source) -> sources.put(prefix + name.replace('.', '/') + ".java", source)));
        return sources;
    }

    // Each behaviour under what it tests (see Subject), in the order sent, with its place in that order and its test's
    // name, unique in the class; only the first of each outcome (see Outcomes#key) is kept
    private static Map<String, List<Map<?, ?>>> grouped(final List<?> each) {
        final Map<String, List<Map<?, ?>>> bySubject = new LinkedHashMap<>();
        final Map<String, MethodNames> names = new LinkedHashMap<>();
        final Set<String> outcomes = new HashSet<>();
        final GroupingPaths paths = GroupingPaths.of(each.stream().map(one -> Values.text((Map<?, ?>) one, "address",
                "/")).collect(Collectors.toList()));
        for (int at = 0; at < each.size(); at++) {
            final Map<Object, Object> one = new LinkedHashMap<>((Map<?, ?>) each.get(at));
            final String path = paths.of(Values.text(one, "address", "/"));
            final String subject = Subject.of(one, path);
            if (outcomes.add(subject + " " + Outcomes.key(one))) {
                one.put(EXPLORED_AT, at);
                one.put(TEST_NAME, names.computeIfAbsent(subject, named -> new MethodNames()).of(one, path));
                bySubject.computeIfAbsent(subject, named -> new ArrayList<>()).add(one);
            }
        }
        return bySubject;
    }

    // The kept behaviours, but those that sent a page template's text (see Unrendered)
    private static List<?> behavioursIn(final File behaviours) throws IOException {
        if (!behaviours.isFile()) {
            return Collections.emptyList();
        }
        return Values.list(Values.object(JsonText.parse(TextFiles.read(behaviours)), behaviours.getName()),
                "behaviours").stream().filter(one -> !Unrendered.holdsTemplateText((Map<?, ?>) one))
                .collect(Collectors.toList());
    }
}
