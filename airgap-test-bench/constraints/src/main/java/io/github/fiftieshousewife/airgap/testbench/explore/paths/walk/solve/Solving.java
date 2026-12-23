package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.MadeRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Prerequisites;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Judging.State;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// The spike's repair loop: each round takes the first path that fires and tries the edits it suggests. With rows
// taken as made, the paths those rows decide are left out first
final class Solving {

    private static final int MOST_ROUNDS = 300;
    private static final int MOST_SOLVES_AGAIN = 3;
    final Set<String> stuck = new HashSet<>();
    final Set<String> seen = new HashSet<>();
    List<PathTo> paths;
    final Solve s;

    Solving(final Solve s) {
        this.s = s;
    }

    // The paths the repair loop solves for: a null use's are left to the rules the body is to be chosen from, as the
    // loop leaves a field out to try it and a null use breaks each such try; a saved row's is no error site
    static List<PathTo> withoutNullUses(final List<PathTo> all) {
        return all.stream()
                .filter(p -> !Site.NULL_USE.equals(p.getSite().getKind()))
                .filter(p -> !Site.ROW_SAVED.equals(p.getSite().getKind()))
                .collect(Collectors.toList());
    }

    void solve(final List<PathTo> solvedFor) {
        paths = withoutNullUses(solvedFor);
        stuck.clear();
        seen.clear();
        seen.add(JsonWriting.of(s.body));
        final int most = mostRounds();
        for (int round = 0; round < most; round++) {
            final Optional<PathTo> firing = paths.stream()
                    .filter(p -> s.judging.state(p) == State.FIRES && !stuck.contains(PathFields.id(p)))
                    .findFirst();
            if (!firing.isPresent()) {
                return;
            }
            new Round(this, firing.get()).run(round);
        }
    }

    // The rounds the request's settings allow: none judges the body as given, for a report that explains it
    private int mostRounds() {
        final String given = s.option("rounds");
        return given == null ? MOST_ROUNDS : Integer.parseInt(given);
    }

    private List<PathTo> solvedOn(final List<PathTo> given) {
        solve(given);
        return paths;
    }

    // The rows of the fields the body must send, taken as made, and the paths left once they are
    List<PathTo> takeRowsAsMade(final List<PathTo> all) {
        s.made = madeFor(all);
        s.made.described().forEach(m -> s.out.println("taken as made: " + m));
        final List<PathTo> left = s.made.strip(all);
        s.out.printf(Locale.ROOT, "paths left once they are made: %d of %d%n", left.size(), all.size());
        return left;
    }

    // Solves with the rows of the fields the body must send taken as made, and again while the body chosen needs
    // fewer of them, as a field that needed one may have been left out
    List<PathTo> solveWithRowsMade(final List<PathTo> all) {
        List<PathTo> left = solvedOn(takeRowsAsMade(all));
        for (int again = 0; again < MOST_SOLVES_AGAIN; again++) {
            final MadeRows still = madeFor(all);
            if (still.fields().equals(s.made.fields())) {
                return left;
            }
            s.made = still;
            s.out.println("solved again with rows taken as made: " + String.join(", ", s.made.fields()));
            left = solvedOn(s.made.strip(all));
        }
        return left;
    }

    private MadeRows madeFor(final List<PathTo> all) {
        return new Prerequisites(s.rows, c -> !Boolean.FALSE.equals(s.evaluating.eval(c))).made(all, s.body);
    }
}
