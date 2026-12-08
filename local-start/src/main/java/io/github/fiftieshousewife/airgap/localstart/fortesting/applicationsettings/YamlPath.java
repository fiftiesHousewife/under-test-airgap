package io.github.fiftieshousewife.airgap.localstart.fortesting.applicationsettings;

import java.util.ArrayDeque;
import java.util.Deque;

// The dotted key of each line of a YAML file, from the keys above it at less indentation.
final class YamlPath {

    private final Deque<Integer> indents = new ArrayDeque<>();
    private final Deque<String> keys = new ArrayDeque<>();

    // The dotted key of a key at this indentation, which is then the parent of the lines indented below it
    String at(final int indent, final String key) {
        while (!indents.isEmpty() && indents.peek() >= indent) {
            indents.pop();
            keys.pop();
        }
        indents.push(indent);
        keys.push(key);
        final StringBuilder dotted = new StringBuilder();
        keys.descendingIterator().forEachRemaining(each -> dotted.append(dotted.length() == 0 ? "" : ".")
                .append(each));
        return dotted.toString();
    }
}
