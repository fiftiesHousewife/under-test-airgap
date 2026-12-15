package io.github.fiftieshousewife.airgap.agent.comparisons;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

// The calls that compare two values the probe can copy from the stack: one object's method taking one object and
// returning a boolean, such as equals, contains or startsWith; Objects.equals; and Enum.valueOf, whose class is
// compared with by its constants
final class CompareCalls {

    private static final Set<String> STATIC = new HashSet<>(Arrays.asList("java/util/Objects.equals",
            "java/lang/Enum.valueOf"));
    private static final Set<String> TAKING_AN_OBJECT = new HashSet<>(Arrays.asList("equals", "contains",
            "containsKey"));
    private static final Set<String> TAKING_TEXT = new HashSet<>(Arrays.asList("equalsIgnoreCase", "startsWith",
            "endsWith", "matches"));

    private CompareCalls() {
    }

    static boolean comparesStatic(final String owner, final String name) {
        return STATIC.contains(owner + "." + name);
    }

    static boolean compares(final String name, final String descriptor) {
        return "(Ljava/lang/Object;)Z".equals(descriptor) && TAKING_AN_OBJECT.contains(name)
                || "(Ljava/lang/String;)Z".equals(descriptor) && TAKING_TEXT.contains(name);
    }
}
