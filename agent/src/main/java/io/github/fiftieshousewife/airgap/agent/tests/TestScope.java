package io.github.fiftieshousewife.airgap.agent.tests;

import io.github.fiftieshousewife.airgap.agent.Allowlist;
import io.github.fiftieshousewife.airgap.agent.CallContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

// A test, as seen by its thread and the threads it starts: its name, every tag it has with its outer scopes' (sorted,
// whoever names them), the thread it started on, and what it allows, starting with what its outer scope allows.
final class TestScope {

    final String test;
    boolean scenario;
    final List<String> tags;
    final String thread = Thread.currentThread().getName();
    final TestScope outer;
    volatile List<String> entries;
    volatile Allowlist allowances;
    volatile boolean running = true;

    // A scenario's name stays the test inside it: Cucumber 4's JUnit 4 runner announces each scenario as a JUnit test
    // from inside the scenario's own run, under a vaguer name. A scenario's own scope is marked once it's made.
    TestScope(final String test, final List<String> tags, final TestScope outer) {
        this.scenario = isScenario(outer);
        this.test = scenario ? outer.test : test;
        this.outer = outer;
        this.tags = union(outer == null ? Collections.<String>emptyList() : outer.tags, tags);
        this.entries = outer == null ? new ArrayList<String>() : outer.entries;
        this.allowances = outer == null ? CallContext.NONE.getAllowances() : outer.allowances;
    }

    private static boolean isScenario(final TestScope scope) {
        return scope != null && scope.scenario;
    }

    private static List<String> union(final List<String> outer, final List<String> inner) {
        final Set<String> all = new TreeSet<>(outer);
        all.addAll(inner);
        return Collections.unmodifiableList(new ArrayList<>(all));
    }
}
