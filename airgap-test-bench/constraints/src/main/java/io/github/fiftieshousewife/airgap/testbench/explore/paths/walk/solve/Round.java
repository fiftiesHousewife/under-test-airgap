package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.SameField.Change;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Codes;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

// One round of the repair loop: each edit the path that fires suggests is tried; one that breaks an earlier path is
// widened to leave out the fields that path needs sent, else dropped; one breaking a check on the same field is
// paired with a second edit; the edit leaving fewest paths failing is kept
final class Round {

    private static final Pattern OWN_FIELDS = Pattern.compile("p0\\.[\\w.$()]*?\\.(\\w+\\()");
    private static final int UNDECIDED = 1000;
    private static final int LEFT_UNDECIDED = 1500;
    private static final int MORE_FIRING_ALLOWED = 2;
    private final Solving solving;
    private final Solve s;
    private final PathTo p;
    private final Tries tries;
    private final List<Integer> earlierClear;
    private Map<String, Object> best;
    private String bestWhy;
    private int bestCount = Integer.MAX_VALUE;
    private int bestFiring;

    Round(final Solving solving, final PathTo p) {
        this.solving = solving;
        this.s = solving.s;
        this.p = p;
        this.tries = new Tries(solving);
        this.earlierClear = IntStream.range(0, solving.paths.indexOf(p))
                .filter(k -> s.judging.state(solving.paths.get(k)) == Judging.State.CLEAR)
                .boxed()
                .collect(Collectors.toList());
    }

    void run(final int round) {
        final int before = s.reports.firingCount(solving.paths);
        s.edits.candidates(p).entrySet().forEach(this::tryEdit);
        if (isWorthShowing()) {
            s.log.add("  round " + round + " tried: " + tries.joined());
        }
        if (isNoBetter(before)) {
            stuck();
            return;
        }
        s.body = best;
        solving.seen.add(JsonWriting.of(s.body));
        solving.stuck.clear();
        s.log.add("round " + round + ": " + bestWhy + "   (failing paths " + before + " -> " + bestCount % UNDECIDED
                + ")   for " + p.getSite().getWhere() + " " + Codes.render(p.getSite().getCode()));
    }

    private boolean isWorthShowing() {
        return bestWhy != null && (bestWhy.endsWith("(undecided)")
                || s.option("tried") != null && String.valueOf(p.getSite()).contains(s.option("tried")));
    }

    // No edit kept, or the best left the path undecided and made more paths fail than before
    private boolean isNoBetter(final int before) {
        return best == null || bestCount >= UNDECIDED && bestFiring > before + MORE_FIRING_ALLOWED;
    }

    private void tryEdit(final Map.Entry<String, Map<String, Object>> c) {
        if (solving.seen.contains(JsonWriting.of(c.getValue()))) {
            tries.add(c.getKey() + ": seen");
            return;
        }
        final Map<String, Object> saved = s.body;
        try {
            s.body = c.getValue();
            usable(new Change(p, saved, c)).ifPresent(edit -> score(new Change(p, saved, edit)));
        } finally {
            s.body = saved;
        }
    }

    // The edit as it is, paired with a second edit where it breaks a check on the same field, or none where it
    // breaks a path earlier or no second edit repairs that check
    private Optional<Map.Entry<String, Map<String, Object>>> usable(final Change first) {
        final Change change = widened(first);
        final Optional<Integer> broken = firstBroken();
        if (broken.isPresent()) {
            tries.add(change.getEdit().getKey() + ": breaks an earlier path "
                    + OWN_FIELDS.matcher(s.reports.describe(solving.paths.get(broken.get()))).replaceAll("$1"));
            return Optional.empty();
        }
        final Optional<PathTo> sameField = s.sameField.brokenOnSameField(solving.paths, change);
        return sameField.isPresent() ? paired(change, sameField.get()) : Optional.of(change.getEdit());
    }

    // The edit, or where it breaks an earlier path that needs other fields sent, the edit leaving those out too
    private Change widened(final Change change) {
        final Optional<Map.Entry<String, Map<String, Object>>> wider = firstBroken()
                .flatMap(k -> s.edits.alsoLeavingOut(change.getEdit(), solving.paths.get(k)));
        wider.ifPresent(w -> s.body = w.getValue());
        return wider.map(w -> new Change(p, change.getBefore(), w)).orElse(change);
    }

    private Optional<Integer> firstBroken() {
        return earlierClear.stream()
                .filter(k -> s.judging.state(solving.paths.get(k)) == Judging.State.FIRES)
                .findFirst();
    }

    private Optional<Map.Entry<String, Map<String, Object>>> paired(final Change change, final PathTo sameField) {
        final Optional<Map.Entry<String, Map<String, Object>>> pair =
                s.sameField.withRepairOf(solving.paths, change, sameField);
        if (!pair.isPresent()) {
            tries.add(change.getEdit().getKey() + ": breaks a check on the same field "
                    + sameField.getSite().getWhere() + " " + Codes.render(sameField.getSite().getCode()));
            return Optional.empty();
        }
        s.body = pair.get().getValue();
        if (solving.seen.contains(JsonWriting.of(s.body))) {
            tries.add(pair.get().getKey() + ": seen");
            return Optional.empty();
        }
        return pair;
    }

    private void score(final Change change) {
        final Judging.State now = s.judging.state(p);
        final int firingNow = s.reports.firingCount(solving.paths);
        final int count = firingNow + (now == Judging.State.MAYBE ? UNDECIDED : 0)
                + LEFT_UNDECIDED * s.sameField.madeUndecided(change);
        final String why = change.getEdit().getKey();
        tries.scored(why, now + " " + count, change.after());
        if (now != Judging.State.FIRES && count < bestCount) {
            best = change.after();
            bestWhy = why + (now == Judging.State.MAYBE ? " (undecided)" : "");
            bestCount = count;
            bestFiring = firingNow;
        }
    }

    private void stuck() {
        solving.stuck.add(PathFields.id(p));
        s.log.add("stuck: " + s.reports.describe(p));
        tries.log();
    }
}
