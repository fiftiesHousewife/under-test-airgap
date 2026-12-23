package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.FailureText;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.EachKeys;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

// The gates on a route to a throw whose edits are offered, in groups, the nearest the throw first in each (see
// NearEdits)
final class NearGates {

    private static final int MOST_GATES = 3;

    private NearGates() {
    }

    // The conditions of the route's gates that read the body, the nearest the throw first, in three groups: those
    // reading a field the response names; the last few of the others; then a few more in the methods of the throw's
    // frames, each reading a field none before it reads, as the branches there led it to the throw
    static List<List<Condition>> nearest(final Route route, final String response, final List<String> frames) {
        final List<Passed> onBody = new ArrayList<>(route.getGates());
        Collections.reverse(onBody);
        onBody.removeIf(p -> !readsTheBody(p.getInHandler()));
        final Set<String> named = FailureText.named(response, onBody.stream()
                .flatMap(p -> PathFields.fields(p.getInHandler()).stream())
                .collect(Collectors.toSet()));
        final List<Condition> onNamed = conditions(Stream.concat(onBody.stream()
                .filter(p -> isOn(p, named)), guards(onBody, named)), onBody.size());
        final List<Condition> last = conditions(onBody.stream()
                .filter(p -> !onNamed.contains(p.getInHandler())), MOST_GATES);
        final Set<String> inFrames = frames.stream()
                .map(f -> f.substring(0, Math.max(0, f.lastIndexOf(':'))))
                .collect(Collectors.toSet());
        return Arrays.asList(onNamed, last, newFields(onBody.stream()
                .filter(p -> inFrames.contains(methodOf(p)))
                .map(Passed::getInHandler), Stream.concat(onNamed.stream(), last.stream())));
    }

    // For each run of gates on a named field, the gate on the body passed just before it that reads none: the check
    // that decides whether the named field is checked at all, as a flag another field sends does
    private static Stream<Passed> guards(final List<Passed> nearestFirst, final Set<String> named) {
        return IntStream.range(1, nearestFirst.size())
                .filter(i -> isOn(nearestFirst.get(i - 1), named) && !isOn(nearestFirst.get(i), named))
                .mapToObj(nearestFirst::get);
    }

    private static boolean isOn(final Passed p, final Set<String> named) {
        return PathFields.fields(p.getInHandler()).stream().anyMatch(named::contains);
    }

    // The first few conditions each reading a field none before it, offered already or taken here, reads
    private static List<Condition> newFields(final Stream<Condition> gates, final Stream<Condition> offered) {
        final Set<String> read = offered.flatMap(c -> PathFields.fields(c).stream())
                .collect(Collectors.toCollection(HashSet::new));
        return gates.filter(c -> PathFields.fields(c).stream().anyMatch(f -> !read.contains(f)))
                .peek(c -> read.addAll(PathFields.fields(c)))
                .limit(MOST_GATES)
                .collect(Collectors.toList());
    }

    private static List<Condition> conditions(final Stream<Passed> gates, final int most) {
        return gates.map(Passed::getInHandler)
                .distinct()
                .limit(most)
                .collect(Collectors.toList());
    }

    private static String methodOf(final Passed p) {
        final MethodRef m = p.getMethod();
        return m == null ? "" : String.format(Locale.ROOT, "%s.%s", m.getOwner().replace('/', '.'), m.getName());
    }

    // Whether it reads a field of the body, or checks each of its keys in turn
    private static boolean readsTheBody(final Condition c) {
        return c != null && (EachKeys.checksEachKey(c) || Stream.of(c.getLeft(), c.getRight())
                .filter(Objects::nonNull)
                .anyMatch(t -> !t.fields().isEmpty()));
    }
}
