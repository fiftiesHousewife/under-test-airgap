package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class ChangedStatics {

    static final Map<String, Object> REGISTERED = new HashMap<>();
    static final Map<String, String> WRAPPED;
    static final Set<String> ADDED_TO = new HashSet<>();
    static final Set<String> READ_ONLY = new HashSet<>(Collections.singletonList("kept"));
    static final String[] CODES = {"A", "B"};
    static final Set<String> INHERITED = new HashSet<>(Collections.singletonList("a"));
    static final Set<String> CHECKED = new HashSet<>(Collections.singletonList("a"));

    static {
        final Map<String, String> filled = new HashMap<>();
        filled.put("a", "x");
        WRAPPED = Collections.unmodifiableMap(filled);
        Collections.addAll(ADDED_TO, "a", "b");
    }

    public void register(final String name, final Object handler) {
        REGISTERED.put(name, handler);
    }

    public boolean isKept(final String name) {
        return READ_ONLY.contains(name) && READ_ONLY.size() > 0;
    }

    public void recode() {
        CODES[0] = "Z";
    }

    public boolean checks(final Checker checker) {
        return checker.check(CHECKED);
    }

    public static class Child extends ChangedStatics {

        public void inherit(final String name) {
            INHERITED.add(name);
        }
    }

    public static class Checker {

        public boolean check(final Set<String> names) {
            return names.contains("a");
        }
    }

    public static class Adding extends Checker {

        @Override
        public boolean check(final Set<String> names) {
            return names.add("b");
        }
    }
}
