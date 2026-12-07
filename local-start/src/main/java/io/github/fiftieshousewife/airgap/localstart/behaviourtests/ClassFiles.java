package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// The test classes for one group of behaviours, OwnersEditBehavioursTest, then OwnersEditBehaviours2Test and so on:
// each takes the next behaviours in the order sent while its file stays within the lines this repo's checks allow,
// and always at least one
final class ClassFiles {

    static final int MOST_LINES = 150;

    private final String main;

    // main: the application's main class
    ClassFiles(final String main) {
        this.main = main;
    }

    // words: the group's package and words, owners.OwnersEdit
    Map<String, String> of(final String words, final List<Map<?, ?>> behaviours) {
        final Map<String, String> files = new LinkedHashMap<>();
        int from = 0;
        while (from < behaviours.size()) {
            final String name = words + "Behaviours" + (files.isEmpty() ? "" : files.size() + 1) + "Test";
            final int to = fitting(name, behaviours, from);
            files.put(name, source(name, behaviours.subList(from, to)));
            from = to;
        }
        return files;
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
