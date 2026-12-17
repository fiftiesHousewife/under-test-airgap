package io.github.fiftieshousewife.airgap.testbench.explore.flow;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.stream.Stream;

/**
 * Where a branch's other sides lead, from a path that takes one: whether each fails, so the branch is a check the path
 * passed, and whether one reaches the path's next branch too, so the branch is no condition the path is under.
 */
public final class BranchSides {

    private final ControlFlow flow;

    /** @param flow the method's control flow */
    public BranchSides(final ControlFlow flow) {
        this.flow = flow;
    }

    /**
     * @param way a branch and the side a path takes
     * @param sites the method's error sites
     * @return whether every other side of the branch fails: each path from it meets an error site before the method
     *     ends, so the branch is a check the path passed, not a condition it is under
     */
    public boolean othersFail(final Dependence way, final Collection<Integer> sites) {
        return flow.successorsOf(way.getBranch()).stream()
                .filter(side -> side != way.getSide())
                .allMatch(side -> !endsUnfailed(side, sites));
    }

    /**
     * @param way a branch and the side a path takes
     * @param nearer the next branch along the path, or the instruction it leads to
     * @param sites the method's error sites
     * @return whether another side of the branch reaches the nearer one too, under no other condition: without passing
     *     an error site, coming round to the branch again, or taking a side of a branch whose other sides end unfailed
     */
    public boolean othersReach(final Dependence way, final int nearer, final Collection<Integer> sites) {
        final Set<Integer> avoided = new HashSet<>(sites);
        avoided.remove(nearer);
        avoided.add(way.getBranch());
        return flow.successorsOf(way.getBranch()).stream()
                .filter(side -> side != way.getSide())
                .anyMatch(side -> side == nearer || reachedPassing(side, avoided, sites).contains(nearer));
    }

    // The instructions a path from one reaches without passing an avoided one, going on past a branch only by a side
    // whose other sides all fail: past a check, not under a condition
    private Set<Integer> reachedPassing(final int from, final Set<Integer> avoided, final Collection<Integer> sites) {
        return reached(from, avoided, at -> flow.successorsOf(at).stream()
                .filter(side -> othersFail(new Dependence(at, side), sites)));
    }

    private boolean endsUnfailed(final int from, final Collection<Integer> sites) {
        return reached(from, sites, at -> flow.successorsOf(at).stream()).stream()
                .anyMatch(at -> flow.successorsOf(at).isEmpty());
    }

    // The instructions a path from one reaches by the sides given, without passing an avoided one
    private static Set<Integer> reached(final int from, final Collection<Integer> avoided,
            final IntFunction<Stream<Integer>> onward) {
        final Set<Integer> seen = new HashSet<>();
        final Deque<Integer> next = new ArrayDeque<>();
        next.add(from);
        while (!next.isEmpty()) {
            final int at = next.poll();
            if (!avoided.contains(at) && seen.add(at)) {
                onward.apply(at).forEach(next::add);
            }
        }
        return seen;
    }
}
