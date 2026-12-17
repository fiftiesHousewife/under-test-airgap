package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origin;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// The paths to an instruction of one method, each as the checks it meets, nearest first; a branch past the nearest
// that isn't a comparison is left out of its path, and so is one whose other sides only fail, a check passed rather
// than a condition the instruction is under
final class MethodPaths {

    private static final Check NOT_A_COMPARISON = new Check(Origin.builder().build(), "", Origin.builder().build());
    private final Checks checks;
    private final Reach reach;
    private final Set<Integer> sites;
    private final Map<Dependence, Boolean> passed = new HashMap<>();

    MethodPaths(final String owner, final MethodNode method, final Collection<Integer> sites)
            throws AnalyzerException {
        this.checks = new Checks(owner, method);
        this.reach = new Reach(ControlFlow.of(owner, method));
        this.sites = new HashSet<>(sites);
    }

    List<List<Check>> to(final int at) {
        return reach.paths(at).stream().map(this::checked).collect(Collectors.toList());
    }

    Checks conditions() {
        return checks;
    }

    // The path's checks; its nearest branch always, and as a check of nothing where it isn't a comparison, such as a
    // switch, so the failure is seen to be that branch's
    private List<Check> checked(final List<Dependence> path) {
        final List<Check> checked = new ArrayList<>();
        for (int place = 0; place < path.size(); place++) {
            final Dependence way = path.get(place);
            final Optional<Check> check = checks.of(way);
            if (place == 0) {
                checked.add(check.orElse(NOT_A_COMPARISON));
            } else if (check.isPresent() && !isPassed(way)) {
                checked.add(check.get());
            }
        }
        return checked;
    }

    private boolean isPassed(final Dependence way) {
        return passed.computeIfAbsent(way, ignored -> reach.othersFail(way, sites));
    }
}
