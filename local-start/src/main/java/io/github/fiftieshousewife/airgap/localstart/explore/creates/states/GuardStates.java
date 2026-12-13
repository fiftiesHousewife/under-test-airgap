package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.Guard;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.GuardReader;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.PassingValues;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.ConditionRows;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Builder;

/**
 * Puts a row in the state a check in the application's code needs, when a try failed on it: the check the exception
 * was thrown on (see GuardReader), the value of the one field it reads that passes it (see PassingValues), and the row
 * of the entity's table the try's SQL found, the last if it found several, set to that value. Each row's column is set
 * once a run, so a check the value doesn't pass isn't tried again on it; the same check failing again sets the row
 * before it, until each row the try found has been set.
 */
@Builder
public final class GuardStates implements Predicate<TryOutcome> {

    private static final Pattern CODE = Pattern.compile("\\b[a-z]+(?:\\.[a-z]+){2,}\\b");

    private final GuardReader reader;
    private final PassingValues values;
    private final ConditionRows rows;
    private final Set<String> done = new HashSet<>();

    // Whether it changed a row, so the try is worth sending again
    @Override
    public boolean test(final TryOutcome outcome) {
        final Fault fault = outcome.getFault();
        if (fault == null || outcome.getStatus() / 100 == 2) {
            return false;
        }
        return guard(outcome).filter(guard -> guard.getTable() != null && guard.getColumns().size() == 1)
                .map(guard -> changed(guard, outcome.getReads())).orElse(false);
    }

    // The check before the throw; else the one that records a code the failure's text holds, for a validator that
    // gathers its failures and throws for them all in another method
    private Optional<Guard> guard(final TryOutcome outcome) {
        final ThrownAt at = ThrownAt.of(outcome.getFault().getAt());
        final Optional<Guard> thrown = reader.of(at, outcome.getFault().getException());
        if (thrown.isPresent() || outcome.getText() == null) {
            return thrown;
        }
        final Matcher code = CODE.matcher(outcome.getText());
        final List<String> codes = new ArrayList<>();
        while (code.find()) {
            codes.add(code.group());
        }
        return codes.stream().map(each -> reader.ofCode(at, each)).filter(Optional::isPresent).map(Optional::get)
                .findFirst();
    }

    private boolean changed(final Guard guard, final List<Lookup> reads) {
        final Map.Entry<String, String> field = guard.getColumns().entrySet().iterator().next();
        final Optional<String> passing = guard.getPassing() == null ? values.valueFor(guard, field.getKey())
                : Optional.of(guard.getPassing());
        final List<Lookup> found = FoundRows.of(reads, guard.getTable());
        if (!passing.isPresent()) {
            return false;
        }
        final Optional<Lookup> row = FoundRows.notYetSet(found, field.getValue(), done);
        return row.isPresent() && setTo(row.get(), field.getValue(), passing.get());
    }

    private boolean setTo(final Lookup row, final String column, final String value) {
        return new FoundRows(rows).set(row, column, value);
    }
}
