package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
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
// application's code where a condition holds a call into it, with the first such call; else from the bytecode alone
final class RuleDecision {

    private final Walker walker;

    RuleDecision(final Walker walker) {
        this.walker = walker;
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
        final Optional<CallTo> run = firstCallIntoTheApplication(terms);
        return run.isPresent()
                ? rule.decided(Decided.BY_RUNNING).why(RuleReading.shown(String.valueOf(run.get())))
                : rule.decided(Decided.FROM_BYTECODE);
    }

    private Optional<CallTo> firstCallIntoTheApplication(final List<Term> terms) {
        return terms.stream()
                .filter(t -> t instanceof CallTo && walker.node(((CallTo) t).getOwner()) != null)
                .map(CallTo.class::cast)
                .findFirst();
    }

    private static Stream<Term> termsOf(final Condition c) {
        return Stream.of(c.getLeft(), c.getRight()).flatMap(Terms::within);
    }
}
