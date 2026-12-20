package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.Parts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdict;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

// Once no path fires that an edit repairs: each field an undecided path reads left out, where that leaves fewer
// undecided and no more firing. What the core can't decide, the body doesn't send
final class Settling {

    private final List<PathTo> paths;
    private final Judge judge;

    Settling(final List<PathTo> paths, final Judge judge) {
        this.paths = paths;
        this.judge = judge;
    }

    Object settled(final Object body, final List<String> log) {
        return leftOut(decided(body, log), log);
    }

    // Each undecided path's fields set where that clears it and leaves fewer undecided and no more firing, as a city
    // an object must hold is given one
    private Object decided(final Object body, final List<String> log) {
        Object decided = body;
        for (int each = 0; each < paths.size(); each++) {
            if (Tally.of(paths, decided, judge).of(each) == Verdict.UNDECIDED) {
                decided = new Deciding(paths, judge).of(each, decided, log);
            }
        }
        return decided;
    }

    private Object leftOut(final Object body, final List<String> log) {
        Object settled = body;
        Tally now = Tally.of(paths, settled, judge);
        for (final FieldPath field : undecidedFields(now)) {
            final Object without = Bodies.without(settled, field);
            final Tally then = Tally.of(paths, without, judge);
            if (then.decidesMoreThan(now)) {
                settled = without;
                now = then;
                log.add(String.format(Locale.ROOT, "leave out %s, which only undecided paths read", field));
            }
        }
        return settled;
    }

    private Set<FieldPath> undecidedFields(final Tally now) {
        final Set<FieldPath> fields = new LinkedHashSet<>();
        for (int each = 0; each < paths.size(); each++) {
            if (now.of(each) == Verdict.UNDECIDED) {
                paths.get(each).getConditions().forEach(condition -> Parts.of(condition)
                        .forEach(part -> FieldPath.of(part).filter(field -> !field.isTop()).ifPresent(fields::add)));
            }
        }
        return fields;
    }
}
