package io.github.fiftieshousewife.airgap.agent.comparisons;

import java.util.ArrayList;
import java.util.List;

// Every method the rewritten classes hold, as class.method(descriptor), by the number its probe passes, so a probe
// carries one number rather than its name
final class MethodNames {

    private static final List<String> ALL = new ArrayList<>();

    private MethodNames() {
    }

    static synchronized int add(final String method) {
        ALL.add(method);
        return ALL.size() - 1;
    }

    static synchronized String get(final int number) {
        return ALL.get(number);
    }
}
