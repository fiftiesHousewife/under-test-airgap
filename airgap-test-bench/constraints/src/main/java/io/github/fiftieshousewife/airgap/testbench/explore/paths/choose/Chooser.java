package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.ChainRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdict;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.MethodRuns;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;

/**
 * Chooses a request's body from the paths to its error sites, starting from the API document's example. While a path
 * fires, the first is repaired by the edit that clears it leaving fewest firing, even when more then fire, as a valid
 * value lets the request reach later checks, but never one that makes a path before it fire, which only moves the
 * failure forward; an edit that only makes it undecided is taken only if no more fire. A
 * body already tried is never tried again, and a path no edit repairs is passed over until the body next changes.
 * Then each field an undecided path reads is left out where that leaves fewer undecided and no more firing.
 */
public final class Chooser {

    private static final int MOST_ROUNDS = 300;
    private final List<PathTo> paths;
    private final Judge judge;
    private final Candidates candidates;

    /**
     * @param paths the ways to each error site the request's handling reaches
     * @param rows the rows the chain made before this request
     * @param runs runs a call only the application's code decides, on its class path
     */
    public Chooser(final List<PathTo> paths, final ChainRows rows, final MethodRuns runs) {
        this.paths = new ArrayList<>(paths);
        this.judge = new Judge(rows, runs);
        this.candidates = new Candidates(judge);
    }

    /**
     * @param example the API document's example body, as maps, lists and plain values
     * @return the body chosen, the log of how, and what the analysis didn't know
     */
    public Choice choose(final Object example) {
        judge.knowing(FieldKinds.of(paths, example));
        final Search search = new Search(Bodies.copy(example));
        boolean repairing = true;
        for (int round = 0; round < MOST_ROUNDS && repairing; round++) {
            repairing = step(search);
        }
        final Object body = new Settling(paths, judge).settled(search.getBody(), search.getLog());
        return new Choice(body, search.getLog(), Gaps.of(paths, new Choosing(example, body, judge)));
    }

    // Repairs the first path that fires and isn't passed over; false once there is none
    private boolean step(final Search search) {
        final Tally now = Tally.of(paths, search.getBody(), judge);
        final OptionalInt firing = IntStream.range(0, paths.size())
                .filter(each -> now.of(each) == Verdict.FIRES && !search.isPassedOver(each))
                .findFirst();
        if (!firing.isPresent()) {
            return false;
        }
        final Optional<Edit> repair = repair(firing.getAsInt(), search, now);
        search.made(repair, firing.getAsInt(), paths.get(firing.getAsInt()).getSite());
        return true;
    }

    private Optional<Edit> repair(final int path, final Search search, final Tally now) {
        Edit best = null;
        for (final Map.Entry<String, Object> each : candidates.of(paths.get(path), search.getBody()).entrySet()) {
            if (search.isSeen(each.getValue())) {
                continue;
            }
            final Tally then = Tally.of(paths, each.getValue(), judge);
            final Edit edit = Edit.of(each, then, path);
            if (!then.firesBefore(path, now) && edit.isBetterThan(best, now.count(Verdict.FIRES))) {
                best = edit;
            }
        }
        return Optional.ofNullable(best);
    }
}
