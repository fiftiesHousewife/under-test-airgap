package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The branches an instruction depends on, each with the side that leads to it, and those branches' own, back to the
 * method's start: the conditions every path to the instruction meets.
 */
public final class Reach {

    private final ControlFlow flow;

    /** @param flow the method's control flow */
    public Reach(final ControlFlow flow) {
        this.flow = flow;
    }

    /**
     * @param at an instruction's index
     * @return the branches it depends on, directly or through another, nearest first
     */
    public Set<Dependence> of(final int at) {
        final Set<Dependence> found = new LinkedHashSet<>();
        final Set<Integer> seen = new LinkedHashSet<>();
        final Deque<Integer> next = new ArrayDeque<>();
        next.add(at);
        while (!next.isEmpty()) {
            final int each = next.poll();
            if (seen.add(each)) {
                direct(each, found, next);
            }
        }
        return found;
    }

    // B depends on branch A by its side S when B is S or every path from S passes B, and some path from A avoids B
    private void direct(final int at, final Set<Dependence> found, final Deque<Integer> next) {
        IntStream.range(0, flow.size()).filter(branch -> flow.successorsOf(branch).size() > 1 && !passes(at, branch))
                .forEach(branch -> sidesTo(at, branch).forEach(side -> {
                    found.add(new Dependence(branch, side));
                    next.add(branch);
                }));
    }

    private List<Integer> sidesTo(final int at, final int branch) {
        return flow.successorsOf(branch).stream().filter(side -> side == at || flow.postDominates(at, side))
                .collect(Collectors.toList());
    }

    private boolean passes(final int at, final int branch) {
        return at != branch && flow.postDominates(at, branch);
    }
}
