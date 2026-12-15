package example.airgap.routes;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

// The JDK's public methods that can reach one of its last steps before a risky call (a native connect, send, lookup,
// process start, library load, exit, or file open, delete, rename, link or new folder) without passing one of the
// agent's hooks. LAST_STEPS holds each kind's last steps, the JDK's own native methods by class and name on any
// supported JDK, as last-steps.txt lists them. A walk back from them ends at a reviewed step inside the JDK, one not
// public, whose reason the reviewed list gives; a reviewed public method is noted, and walked on from if abstract.
final class Routes {

    static final Map<String, List<String>> LAST_STEPS = lastSteps();

    private static final List<String> GENERAL = Arrays.asList("java/lang/Object", "java/lang/Runnable",
            "java/util/concurrent/Callable", "java/security/PrivilegedAction",
            "java/security/PrivilegedExceptionAction", "java/lang/Iterable", "java/util/Iterator",
            "java/lang/Comparable", "java/lang/AutoCloseable", "java/io/Closeable", "java/lang/Thread");

    private final CallGraph graph;
    private final Set<String> hookedMethods;
    private final Set<String> reviewed;

    Routes(final CallGraph graph, final Set<String> reviewed) {
        this.graph = graph;
        this.hookedMethods = HookedMethods.find();
        this.reviewed = reviewed;
    }

    private static Map<String, List<String>> lastSteps() {
        final Map<String, List<String>> steps = new TreeMap<>();
        for (final String line : ResourceLines.read("last-steps.txt")) {
            final String[] kindAndStep = line.split("\\s+", 2);
            steps.computeIfAbsent(kindAndStep[0], ignoredKind -> new ArrayList<>()).add(kindAndStep[1]);
        }
        return Collections.unmodifiableMap(steps);
    }

    // Returns the last steps of this kind found on this JDK
    List<String> lastStepsOf(final String kind) {
        final List<String> found = new ArrayList<>();
        for (final String step : LAST_STEPS.get(kind)) {
            final int dot = step.lastIndexOf('.');
            found.addAll(graph.methodsNamed(step.substring(0, dot), step.substring(dot + 1)));
        }
        return found;
    }

    // Returns each public method that reaches a last step of the kind, with one route from it to that step
    Map<String, String> unhooked(final String kind) {
        return new Walk(lastStepsOf(kind)).run();
    }

    // A walk passes a hooked method only to an override that runs in its place, past its hook
    private boolean passable(final String method, final String caller) {
        return !hookedMethods.contains(caller) || graph.runsInsteadOf(method, caller);
    }

    // Returns the hooked methods found on this JDK
    Set<String> hooked() {
        return Collections.unmodifiableSet(hookedMethods);
    }

    // Whether a method is one every kind of object has, or a general callback's, such as Runnable.run. A route
    // through one carries on from the code that made the callback instead (see CallGraph), since following
    // everything that calls hashCode or run would lead everywhere.
    private static boolean isGeneral(final String method) {
        for (final String owner : GENERAL) {
            if (method.startsWith(owner + ".")) {
                return true;
            }
        }
        return method.startsWith("java/util/function/");
    }

    // A walk back from a kind's last steps, never through a hooked method, noting each public JDK method on the way.
    // It stops at a public method unless it is abstract: then JDK code calling it may lead to other ones.
    private final class Walk {
        private final Map<String, String> routeTo = new HashMap<>();
        private final Deque<String> queue = new ArrayDeque<>();
        private final Map<String, String> found = new TreeMap<>();

        Walk(final List<String> lastSteps) {
            for (final String step : lastSteps) {
                routeTo.put(step, step);
                queue.add(step);
            }
        }

        Map<String, String> run() {
            while (!queue.isEmpty()) {
                visit(queue.remove());
            }
            return found;
        }

        private void visit(final String method) {
            if (isGeneral(method)) {
                return;
            }
            final boolean api = graph.isApi(method);
            final boolean reviewedStep = isReviewedStep(method, api);
            if (api || reviewedStep) {
                found.put(method, routeTo.get(method));
            }
            if (walksOnFrom(method, api, reviewedStep)) {
                walkToCallers(method);
            }
        }

        private boolean isReviewedStep(final String method, final boolean api) {
            return !api && reviewed.contains(method);
        }

        // A public method ends the walk unless abstract; a reviewed step inside the JDK ends it
        private boolean walksOnFrom(final String method, final boolean api, final boolean reviewedStep) {
            return api ? graph.isAbstract(method) : !reviewedStep;
        }

        private void walkToCallers(final String method) {
            for (final String caller : graph.callersOf(method)) {
                if (passable(method, caller) && !routeTo.containsKey(caller)) {
                    routeTo.put(caller, caller + " -> " + routeTo.get(method));
                    queue.add(caller);
                }
            }
        }
    }
}
