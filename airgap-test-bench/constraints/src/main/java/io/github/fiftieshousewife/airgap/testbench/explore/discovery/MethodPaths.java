package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.flow.BranchSides;
import io.github.fiftieshousewife.airgap.testbench.explore.flow.ControlFlow;
import io.github.fiftieshousewife.airgap.testbench.explore.flow.Dependence;
import io.github.fiftieshousewife.airgap.testbench.explore.flow.Reach;
import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origin;
import java.util.ArrayList;
import java.util.Arrays;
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
// than a condition the instruction is under, and one whose other side reaches the path's next branch too
final class MethodPaths {

    private static final Check NOT_A_COMPARISON = new Check(Origin.builder().build(), "", Origin.builder().build());
    private final Checks checks;
    private final Reach reach;
    private final BranchSides sides;
    private final Set<Integer> sites;
    private final Map<Dependence, Boolean> passed = new HashMap<>();
    private final Map<List<Integer>, Boolean> reaching = new HashMap<>();

    MethodPaths(final String owner, final MethodNode method, final Collection<Integer> sites)
            throws AnalyzerException {
        this.checks = new Checks(owner, method);
        final ControlFlow flow = ControlFlow.of(owner, method);
        this.reach = new Reach(flow);
        this.sides = new BranchSides(flow);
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
            } else if (check.isPresent() && isCondition(way, path.get(place - 1).getBranch())) {
                checked.add(check.get());
            }
        }
        return checked;
    }

    private boolean isCondition(final Dependence way, final int nearer) {
        return !isPassed(way) && !reaching.computeIfAbsent(Arrays.asList(way.getBranch(), way.getSide(), nearer),
                ignored -> sides.othersReach(way, nearer, sites));
    }

    private boolean isPassed(final Dependence way) {
        return passed.computeIfAbsent(way, ignored -> sides.othersFail(way, sites));
    }
}
