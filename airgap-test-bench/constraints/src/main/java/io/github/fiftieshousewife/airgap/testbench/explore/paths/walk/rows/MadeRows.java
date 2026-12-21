package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The rows the solve takes as made before the request is sent: each row of a field the body must send, in the state
 * the handler's sites need. Their lookups are unknown to the solve, and the paths that need one of them missing, or in
 * another state, are left out, so the solve neither works round a missing row nor reads one. {@link #NONE} takes no
 * row as made, so the solve reads the rows the stand-in database holds.
 */
public final class MadeRows {

    public static final MadeRows NONE = new MadeRows(null, Collections.emptyList(), Collections.emptySet());

    private final DbRows rows;
    private final List<Lookup> made;
    private final Set<Condition> wrongState;
    private final Map<String, String> entityByOwner = new HashMap<>();

    MadeRows(final DbRows rows, final List<Lookup> made, final Set<Condition> wrongState) {
        this.rows = rows;
        this.made = made;
        this.wrongState = wrongState;
    }

    /** @return the body fields whose rows are taken as made */
    public List<String> fields() {
        return made.stream()
                .map(l -> l.field)
                .collect(Collectors.toList());
    }

    /** @return each row taken as made, as the solve's log shows it */
    public List<String> described() {
        return made.stream()
                .map(l -> String.format(Locale.ROOT, "%s -> %s, sent for %s", l.field, rows.entities.table(l.entity),
                        l.neededFor))
                .collect(Collectors.toList());
    }

    /**
     * @param c a call a condition makes
     * @return whether it looks up a row taken as made
     */
    public boolean finds(final CallTo c) {
        if (made.isEmpty()) {
            return false;
        }
        final String entity =
                entityByOwner.computeIfAbsent(c.getOwner(), o -> String.valueOf(rows.entities.entityOf(o)));
        return made.stream()
                .anyMatch(l -> l.entity.equals(entity) && c.getArguments()
                        .stream()
                        .anyMatch(a -> l.field.equals(RowTerms.asSent(a))));
    }

    /**
     * @param paths the paths to the handler's error sites
     * @return the paths that may still be taken once the rows are made
     */
    public List<PathTo> strip(final List<PathTo> paths) {
        if (made.isEmpty()) {
            return paths;
        }
        return paths.stream()
                .filter(p -> p.getConditions()
                        .stream()
                        .noneMatch(this::ruledOut))
                .collect(Collectors.toList());
    }

    // A condition that can't hold once the rows are made: one on a made row's state, or one that needs it missing
    private boolean ruledOut(final Condition c) {
        if (wrongState.contains(c)) {
            return true;
        }
        final Term missing = RowTerms.missingRow(c);
        return missing != null && RowTerms.isRow(missing, this::finds);
    }
}
