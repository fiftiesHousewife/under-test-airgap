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
 * in the sub-package {@code airgap} of the application's own: a class for each first part of the path,
 * {@code OwnersBehavioursTest}, its tests in the order the explorer sent them, each named as a sentence for what its
 * behaviour does, and the class {@code Requests} they send with.
 */
public final class BehaviourTests {

    private BehaviourTests() {
    }

    /**
     * @param behaviours the explorer's behaviours file
     * @param main the application's main class, beside which {@code <Application>ForTesting} is
     * @return each source file's path under the Java folder, such as
     *     {@code org/example/airgap/OwnersBehavioursTest.java}, and its source; nothing if there were no behaviours
     * @throws IOException if the behaviours can't be read
     */
    public static Map<String, String> launching(final File behaviours, final String main) throws IOException {
        final Map<String, List<Map<?, ?>>> grouped = grouped(behavioursIn(behaviours));
        final Map<String, String> sources = new LinkedHashMap<>();
        if (grouped.isEmpty()) {
            return sources;
        }
        final String folder = TestClass.packageOf(main).replace('.', '/');
        final String prefix = folder.isEmpty() ? "" : folder + "/";
        sources.put(prefix + RequestsType.NAME + ".java", TestClass.requests(main).toString());
        grouped.forEach((name, each) -> sources.put(prefix + name + ".java",
                TestClass.of(main, name, each).toString()));
        return sources;
    }

    // Each behaviour under its class's name, OwnersBehavioursTest, in the order sent
    private static Map<String, List<Map<?, ?>>> grouped(final List<?> each) {
        final Map<String, List<Map<?, ?>>> grouped = new LinkedHashMap<>();
        for (final Object behaviour : each) {
            final Map<?, ?> one = (Map<?, ?>) behaviour;
            grouped.computeIfAbsent(Words.ofFirstPart(Values.text(one, "address", "/")) + "BehavioursTest",
                    name -> new ArrayList<>()).add(one);
        }
        return grouped;
    }

    private static List<?> behavioursIn(final File behaviours) throws IOException {
        if (!behaviours.isFile()) {
            return Collections.emptyList();
        }
        return Values.list(Values.object(JsonText.parse(TextFiles.read(behaviours)), behaviours.getName()),
                "behaviours");
    }
}
