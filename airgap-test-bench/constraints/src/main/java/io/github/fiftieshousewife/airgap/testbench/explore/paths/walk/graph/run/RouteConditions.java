package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.List;
import java.util.stream.Collectors;

// The conditions on the body along a route, which the walk to a return chooses the body by
final class RouteConditions {

    private RouteConditions() {
    }

    static List<Condition> bodyConditions(final Route r) {
        return r.getGates()
                .stream()
                .map(Passed::getInHandler)
                .filter(c -> onBody(c) && !isLoop(c))
                .collect(Collectors.toList());
    }

    static List<String> texts(final List<Condition> conditions) {
        return conditions.stream()
                .map(Condition::toString)
                .collect(Collectors.toList());
    }

    // Whether a loop over the body's items goes round again, which the body decides: an edit sends more or fewer
    static boolean isLoop(final Condition c) {
        return String.valueOf(c.getLeft()).endsWith(".hasNext()");
    }

    static boolean onBody(final Condition c) {
        return BodyPaths.mentionsBody(c.getLeft()) || BodyPaths.mentionsBody(c.getRight());
    }
}
