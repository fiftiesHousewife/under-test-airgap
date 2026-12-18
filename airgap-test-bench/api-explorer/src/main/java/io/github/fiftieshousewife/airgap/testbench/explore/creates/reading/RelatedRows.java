package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.RowConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.JoinRead;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.SqlNames;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Two ids the body sends that a join table must relate: the try read the join table by one, as a group's members by the
// group's id, and the rows held none of the other in its column, each field referring to the table the join table's key
// on it refers to (see JoinTables). The first field asks for the join table's row holding both values, made with SQL,
// as the two rows passed their own checks; neither field changes. A value more than one field sent is passed over,
// since a lookup is tied to its field by its value; and a try that ended in a server error gets none, as
// ReferencedRows' doesn't
final class RelatedRows {

    private RelatedRows() {
    }

    static List<Lookup> of(final CreateRequestRules model, final TryOutcome read, final Map<String, String> body) {
        final List<Lookup> lookups = new ArrayList<>();
        if (read.getStatus() / 100 == 5 || read.getJoinReads().isEmpty()) {
            return lookups;
        }
        final Map<String, String> targets = targets(model, body);
        read.getJoinReads().stream()
                .filter(join -> onlyField(body, join.getValue()).map(targets::get)
                        .filter(join.getRefersTo()::equals).isPresent())
                .forEach(join -> lookups.addAll(unrelated(targets, join, body)));
        return lookups;
    }

    // The lookup for each other key's id the body sends that the rows read didn't hold
    private static List<Lookup> unrelated(final Map<String, String> targets, final JoinRead join,
            final Map<String, String> body) {
        final List<Lookup> lookups = new ArrayList<>();
        join.getOthers().forEach((column, target) -> body.forEach((path, value) -> {
            if (target.equals(targets.get(path)) && join.getHeld().containsKey(column)
                    && !join.getHeld().get(column).contains(value) && onlyField(body, value).isPresent()) {
                lookups.add(relating(join, column, value));
            }
        }));
        return lookups;
    }

    private static Optional<String> onlyField(final Map<String, String> body, final String value) {
        return value == null || Collections.frequency(body.values(), value) != 1 ? Optional.empty()
                : body.entrySet().stream().filter(each -> value.equals(each.getValue())).map(Map.Entry::getKey)
                        .findFirst();
    }

    // The table.column each field's value refers to, by the model's rules from any source
    private static Map<String, String> targets(final CreateRequestRules model, final Map<String, String> body) {
        final Map<String, String> targets = new HashMap<>();
        final RequestValues chosen = RequestValues.of(body);
        body.keySet().forEach(path -> model.effectiveRule(FieldPath.of(path), RuleKind.REFERENCES, chosen)
                .map(Rule::getValues)
                .filter(values -> !values.isEmpty())
                .ifPresent(values -> targets.put(path, SqlNames.plain(values.get(0)))));
        return targets;
    }

    private static Lookup relating(final JoinRead join, final String column, final String value) {
        return Lookup.builder().table(join.getTable()).column(join.getColumn()).value(join.getValue()).found(false)
                .relating(true).conditions(RowConditions.builder().table(join.getTable()).lookedUpBy(join.getColumn())
                        .own(Collections.singletonMap(column, value)).build()).build();
    }
}
