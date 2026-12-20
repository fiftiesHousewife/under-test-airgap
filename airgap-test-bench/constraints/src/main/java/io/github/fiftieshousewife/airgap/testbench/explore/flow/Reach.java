package io.github.fiftieshousewife.airgap.testbench.explore.flow;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;

/**
 * The branches an instruction depends on, each with the side that leads to it, and those branches' own, back to the
 * method's start: the conditions every path to the instruction meets.
 */
public final class Reach {

    static final int MOST_PATHS = 64;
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
                direct(each).forEach(way -> {
                    found.add(way);
                    next.add(way.getBranch());
                });
            }
        }
        return found;
    }

    /**
     * @param at an instruction's index
     * @return each way to it: the branches one path passes, nearest first, all of whose sides it takes. A branch
     *     passed twice, round a loop, ends a path, and at most 64 are kept
     */
    public List<List<Dependence>> paths(final int at) {
        return paths(at, MOST_PATHS);
    }

    /**
     * @param at an instruction's index
     * @param most the most paths to build
     * @return each way to it, as {@link #paths(int)} builds them, stopping at the most
     */
    public List<List<Dependence>> paths(final int at, final int most) {
        final List<List<Dependence>> paths = new ArrayList<>();
        extend(at, Collections.emptyList(), new Room(paths, most));
        return paths;
    }

    private void extend(final int at, final List<Dependence> path, final Room room) {
        final List<List<Dependence>> paths = room.paths;
        final List<Dependence> ways = direct(at).stream()
                .filter(way -> path.stream().noneMatch(on -> on.getBranch() == way.getBranch()))
                .collect(Collectors.toList());
        if (ways.isEmpty() && paths.size() < room.most) {
            paths.add(path);
        }
        for (final Dependence way : ways) {
            if (paths.size() >= room.most) {
                return;
            }
            final List<Dependence> longer = new ArrayList<>(path);
            longer.add(way);
            extend(way.getBranch(), longer, room);
        }
    }

    // B depends on branch A by its side S when B is S or every path from S passes B, and some path from A avoids B
    private List<Dependence> direct(final int at) {
        return IntStream.range(0, flow.size())
                .filter(branch -> flow.successorsOf(branch).size() > 1 && !passes(at, branch)).boxed()
                .flatMap(branch -> sidesTo(at, branch).stream().map(side -> new Dependence(branch, side)))
                .collect(Collectors.toList());
    }

    private List<Integer> sidesTo(final int at, final int branch) {
        return flow.successorsOf(branch).stream().filter(side -> side == at || flow.postDominates(at, side))
                .collect(Collectors.toList());
    }

    private boolean passes(final int at, final int branch) {
        return at != branch && flow.postDominates(at, branch);
    }

    // The paths built so far, and how many may be built
    @RequiredArgsConstructor
    private static final class Room {

        private final List<List<Dependence>> paths;
        private final int most;
    }
}
