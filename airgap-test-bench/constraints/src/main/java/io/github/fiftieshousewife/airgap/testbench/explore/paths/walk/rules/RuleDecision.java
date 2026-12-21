package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.DbRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// How a site's rule is decided, from the conditions on the body of every path to it, those off the body (a query
// parameter, the user's rights) being merged: undecided where a term is unknown, with each reason; by running the
// application's code where a condition holds a call into it that isn't known without running it and finds no rows,
// with the first; depending on the database's rows where each such call finds rows; else from the bytecode alone
final class RuleDecision {

    private final KnownWithoutRunning calls;
    private final DbRows rows;

    RuleDecision(final Walker walker, final DbRows rows) {
        this.calls = new KnownWithoutRunning(walker);
        this.rows = rows;
    }

    Rule.RuleBuilder decided(final List<PathTo> atSite, final Rule.RuleBuilder rule) {
        final List<Term> terms = atSite.stream()
                .flatMap(p -> p.getConditions().stream())
                .filter(c -> !PathFields.fields(c).isEmpty())
                .flatMap(RuleDecision::termsOf)
                .collect(Collectors.toList());
        final TreeSet<String> unknown = terms.stream()
                .filter(t -> t instanceof Unknown)
                .map(t -> ((Unknown) t).getWhy())
                .collect(Collectors.toCollection(TreeSet::new));
        if (!unknown.isEmpty()) {
            return rule.decided(Decided.UNDECIDED).why(String.join(", ", unknown));
        }
        final List<CallTo> unknownCalls = terms.stream()
                .filter(calls::isIntoTheApplication)
                .map(CallTo.class::cast)
                .filter(c -> rows.isFind(c) || !calls.isKnown(c))
                .collect(Collectors.toList());
        return unknownCalls.isEmpty() ? rule.decided(Decided.FROM_BYTECODE) : byCall(unknownCalls, rule);
    }

    // Depending on the database's rows where every call not known without running finds rows, with the first find
    private Rule.RuleBuilder byCall(final List<CallTo> unknownCalls, final Rule.RuleBuilder rule) {
        final Optional<CallTo> run = unknownCalls.stream()
                .filter(c -> !rows.isFind(c))
                .findFirst();
        return rule.decided(run.isPresent() ? Decided.BY_RUNNING : Decided.ON_ROWS)
                .why(RuleReading.shown(String.valueOf(run.orElse(unknownCalls.get(0)))));
    }

    private static Stream<Term> termsOf(final Condition c) {
        return Stream.of(c.getLeft(), c.getRight()).flatMap(Terms::within);
    }
}
