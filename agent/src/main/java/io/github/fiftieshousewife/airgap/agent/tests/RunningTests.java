package io.github.fiftieshousewife.airgap.agent.tests;

import io.github.fiftieshousewife.airgap.agent.Allowlist;
import io.github.fiftieshousewife.airgap.agent.CallContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The test running on each thread, its tags, the thread it started on, and what it allows. Threads a test starts
 * share it while it runs, so a pool the test fills works for it; once it ends, none of them run it, so a pool that
 * outlives its test (OkHttp's, Hikari's, Spring's, JGroups') isn't allowed what the test was. Such a thread still
 * remembers the test it was started during, and its calls name it, so a call from a cluster's or a cache's own thread
 * can be traced to the test, or the test class's set-up, that started that thread. A call on a thread with no test of
 * its own names the tests running elsewhere in the JVM at the time.
 *
 * <p>TestScopes nest: a test class's scope covers its set-up (BeforeAll, the test instance, Spring's start-up) and
 * tear-down, and each of its tests runs in a scope inside it that starts with what the class allows. When the test
 * ends, the class's scope is back. Loaded by the bootstrap class loader, like the gates.</p>
 */
public final class RunningTests {

    private static final InheritableThreadLocal<TestScope> SCOPE = new InheritableThreadLocal<>();
    private static final Set<TestScope> RUNNING = ConcurrentHashMap.newKeySet();

    private RunningTests() {
    }

    private static TestScope runningHere() {
        final TestScope scope = SCOPE.get();
        return scope != null && scope.running ? scope : null;
    }

    /** A test ({@code class.method}, or a scenario), or a test class's set-up, starts on this thread. */
    public static void enter(final String test) {
        enter(test, Collections.<String>emptyList());
    }

    /**
     * A test starts on this thread, inside any running there, with its tags; it has its class's tags as well.
     *
     * @param test the test, as {@code class.method}, a test class, or a scenario
     * @param tags its tags, such as JUnit's {@code @Tag}s or Cucumber's
     */
    public static void enter(final String test, final List<String> tags) {
        start(new TestScope(test, tags, runningHere()));
    }

    /** A Cucumber scenario ({@code file:line name}) starts here, with its tags: its name stays the test inside it. */
    public static void enterScenario(final String scenario, final List<String> tags) {
        final TestScope scope = new TestScope(scenario, tags, runningHere());
        scope.scenario = true;
        start(scope);
    }

    private static void start(final TestScope scope) {
        SCOPE.set(scope);
        RUNNING.add(scope);
    }

    /** @return the test running on this thread, or {@code null} */
    public static String current() {
        final TestScope scope = runningHere();
        return scope == null ? null : scope.test;
    }

    /** The test or test class on this thread has finished, here and in every thread it started. */
    public static void leave() {
        final TestScope scope = SCOPE.get();
        if (scope == null) {
            return;
        }
        scope.running = false;
        RUNNING.remove(scope);
        if (scope.outer != null && scope.outer.running) {
            SCOPE.set(scope.outer);
        } else {
            SCOPE.remove();
        }
    }

    /** Adds to what the scope on this thread allows, starting one for no test if there is none. */
    public static void allow(final String... targets) {
        TestScope scope = runningHere();
        if (scope == null) {
            scope = new TestScope(null, Collections.<String>emptyList(), null);
            SCOPE.set(scope);
        }
        final List<String> entries = new ArrayList<>(scope.entries);
        entries.addAll(Arrays.asList(targets));
        scope.allowances = new Allowlist(entries);
        scope.entries = entries;
    }

    /** @return the scope running on this thread, to hand over to another, or {@code null} */
    public static Object toHandOver() {
        return runningHere();
    }

    /**
     * Makes a handed-over scope this thread's, while a handed-over task runs.
     *
     * @param scope the scope from {@link #toHandOver()}, or {@code null} for none
     * @return the scope this thread had, to put back afterwards
     */
    public static Object adopt(final Object scope) {
        final TestScope outer = SCOPE.get();
        if (scope == null) {
            SCOPE.remove();
        } else {
            SCOPE.set((TestScope) scope);
        }
        return outer;
    }

    /** @return what's known of this thread's test, or, with none running, of the test it was started during */
    public static CallContext context() {
        final TestScope scope = SCOPE.get();
        if (scope != null && scope.running) {
            return CallContext.builder().test(scope.test).tags(scope.tags).testThread(scope.thread)
                    .allowances(scope.allowances).build();
        }
        final CallContext.CallContextBuilder none = CallContext.builder().allowances(CallContext.NONE.getAllowances())
                .testsRunning(testsRunning());
        return scope == null || scope.test == null ? none.build()
                : none.startedDuringTest(scope.test).startedDuringThread(scope.thread).build();
    }

    // The tests running anywhere in the JVM, innermost only: a test class whose test is running isn't named twice.
    private static List<String> testsRunning() {
        final Set<String> tests = new TreeSet<>();
        final Set<TestScope> outers = new HashSet<>();
        for (final TestScope scope : RUNNING) {
            outers.add(scope.outer);
        }
        for (final TestScope scope : RUNNING) {
            if (scope.test != null && !outers.contains(scope)) {
                tests.add(scope.test);
            }
        }
        return Collections.unmodifiableList(new ArrayList<>(tests));
    }
}
