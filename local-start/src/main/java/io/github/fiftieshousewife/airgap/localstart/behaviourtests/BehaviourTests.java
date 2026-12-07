package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The explorer's behaviours as RestAssured tests of the application started through {@code <Application>ForTesting},
 * in the sub-package {@code airgap} of the application's own: a class for each first two words of the path, in a
 * package for its first word, {@code owners.OwnersEditBehavioursTest}, cut into numbered classes where one would be
 * longer than this repo's checks allow; its tests in the order the explorer sent them, each named as a sentence for
 * what its behaviour does; and the class {@code Requests} they send with. A source's path starts {@link #JAVA}, a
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
     * @return each file's path and its text: a source under {@link #JAVA}, such as
     *     {@code java/org/example/airgap/OwnersBehavioursTest.java}, and the fixture of the explorer's behaviours
     *     under {@link #RESOURCES}; nothing if there were no behaviours
     * @throws IOException if the behaviours can't be read
     */
    public static Map<String, String> launching(final File behaviours, final String main) throws IOException {
        final Map<String, List<Map<?, ?>>> grouped = grouped(behavioursIn(behaviours));
        final Map<String, String> sources = new LinkedHashMap<>();
        if (grouped.isEmpty()) {
            return sources;
        }
        final String folder = TestClass.packageOf(main).replace('.', '/');
        final String prefix = JAVA + (folder.isEmpty() ? "" : folder + "/");
        sources.put(prefix + RequestsType.NAME + ".java", TestClass.requests(main).toString());
        sources.put(prefix + ExploredType.NAME + ".java", TestClass.explored(main).toString());
        sources.put(prefix + RequestsForm.NAME + ".java", TestClass.form(main).toString());
        sources.put(RESOURCES + (folder.isEmpty() ? "" : folder + "/") + ExploredType.FIXTURE,
                TextFiles.read(behaviours));
        final ClassFiles files = new ClassFiles(main);
        grouped.forEach((words, each) -> files.of(words, each)
                .forEach((name, source) -> sources.put(prefix + name.replace('.', '/') + ".java", source)));
        return sources;
    }

    // Each behaviour under the first two words of its path, OwnersEdit, in the order sent, with its place in that
    // order and its test's name, unique in the group, so no two of the group's classes share a name
    private static Map<String, List<Map<?, ?>>> grouped(final List<?> each) {
        final Map<String, List<Map<?, ?>>> byPath = new LinkedHashMap<>();
        final Map<String, MethodNames> names = new LinkedHashMap<>();
        for (int at = 0; at < each.size(); at++) {
            final Map<Object, Object> one = new LinkedHashMap<>((Map<?, ?>) each.get(at));
            final String address = Values.text(one, "address", "/");
            final String words = Words.ofPackage(address) + "." + Words.ofLeadingParts(address);
            one.put(EXPLORED_AT, at);
            one.put(TEST_NAME, names.computeIfAbsent(words, group -> new MethodNames()).of(one));
            byPath.computeIfAbsent(words, group -> new ArrayList<>()).add(one);
        }
        return byPath;
    }

    private static List<?> behavioursIn(final File behaviours) throws IOException {
        if (!behaviours.isFile()) {
            return Collections.emptyList();
        }
        return Values.list(Values.object(JsonText.parse(TextFiles.read(behaviours)), behaviours.getName()),
                "behaviours");
    }
}
