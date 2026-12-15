package io.github.fiftieshousewife.airgap.testbench.behaviourtests;

import io.github.fiftieshousewife.airgap.testbench.behaviourtests.written.RowsWritten;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// The test classes for one subject's behaviours, each with the fixture of the data its tests met: PlaceAnOrderTest,
// then PlaceAnOrderContinuedTest, PlaceAnOrderContinuedAgainTest and so on: each takes the next behaviours in the
// order sent while its file stays within the lines this repo's checks allow, and always at least one
final class ClassFiles {

    static final int MOST_LINES = 150;
    static final String TABLES_WRITTEN = "~tablesWritten";

    private final String main;

    // main: the application's main class
    ClassFiles(final String main) {
        this.main = main;
    }

    // words: the subject's package and class, orders.PlaceAnOrder
    Map<String, List<Map<?, ?>>> of(final String words, final List<Map<?, ?>> behaviours) {
        final Map<String, List<Map<?, ?>>> files = new LinkedHashMap<>();
        int from = 0;
        while (from < behaviours.size()) {
            final String name = words + continued(files.size()) + "Test";
            final int to = fitting(name, behaviours, from);
            files.put(name, behaviours.subList(from, to));
            from = to;
        }
        return files;
    }

    // The fixture beside a class: the data each of its tests met, by the test's name, and the tables its request
    // writes, by its name with ~tablesWritten after it; none if none met any
    static String fixtureOf(final List<Map<?, ?>> behaviours) {
        final Map<String, List<String>> data = new LinkedHashMap<>();
        behaviours.stream().filter(behaviour -> !Values.texts(behaviour, "data").isEmpty()).forEach(behaviour -> {
            final String name = Values.text(behaviour, BehaviourTests.TEST_NAME, "test");
            data.put(name, Values.texts(behaviour, "data"));
            final List<String> written = RowsWritten.tablesWrittenBy(behaviour);
            if (!written.isEmpty()) {
                data.put(name + TABLES_WRITTEN, written);
            }
        });
        return data.isEmpty() ? "" : JsonWriting.of(data) + "\n";
    }

    private static String continued(final int before) {
        return before == 0 ? "" : "Continued" + String.join("", Collections.nCopies(before - 1, "Again"));
    }

    // Where the class that starts at from ends: the most behaviours whose file fits, and at least one
    private int fitting(final String name, final List<Map<?, ?>> behaviours, final int from) {
        int to = from + 1;
        while (to < behaviours.size() && lines(source(name, behaviours.subList(from, to + 1))) <= MOST_LINES) {
            to++;
        }
        return to;
    }

    private String source(final String name, final List<Map<?, ?>> behaviours) {
        return TestClass.of(main, name, behaviours).toString();
    }

    private static long lines(final String source) {
        return source.chars().filter(character -> character == '\n').count();
    }
}
