package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The rule a request breaks on one path to an error site: the path's nearest check of a field of the body, read as
 * what the body must meet instead, such as {@code minimum 1} where {@code type < 1} throws; checks of anything else,
 * such as a builder's own setting, are passed over. Where the next check of a field tests another for a value, the
 * rule holds only when that field is sent it, or, where it tests only that the other is sent, whenever it is. A field
 * whose sending fails while another is sent isn't taken beside it, and one needed only under a test that it is sent
 * isn't needed. A check failing where two fields differ makes the
 * first {@code sameAs} the second. A failure where an enum's own test of the field's constant is false holds the
 * field to the constants it is true for. A field needed only past a test of another field that can't be read as a
 * condition isn't needed, and one not taken past a test of the application's own state, such as a row a repository
 * read, may be taken.
 */
public final class PathRules {

    private static final Map<String, RuleKind> BOUNDS = keywordsBroken();
    private static final Map<RuleKind, RuleKind> LENGTHS = lengthKinds();
    private final String where;

    /** @param where the method the path is in, as {@code class.method} */
    public PathRules(final String where) {
        this.where = where;
    }

    /**
     * @param path the checks one path to an error site meets, nearest first
     * @return the rule broken there; none if the nearest check isn't of a field the body was read for
     */
    public Optional<Rule> of(final List<Check> path) {
        final List<Compared> onTheBody = path.stream().map(Compared::of).filter(Optional::isPresent)
                .map(Optional::get).collect(Collectors.toList());
        final Optional<Rule> same = Equalities.rule(path, onTheBody, where);
        if (same.isPresent()) {
            return same;
        }
        final Optional<Condition> when = onTheBody.size() > 1 ? NextChecks.condition(onTheBody.get(1))
                .filter(condition -> !condition.getPath().equals(onTheBody.get(0).getPath())) : Optional.empty();
        final boolean nearest = !path.isEmpty() && Compared.of(path.get(0)).isPresent();
        final Optional<Rule> broken = onTheBody.isEmpty() ? Optional.empty()
                : met(onTheBody.get(0), when.filter(ignored -> nearest)).filter(rule -> !isGuarded(rule, onTheBody))
                .filter(rule -> !NextChecks.isNeededPastAnUnreadTest(rule, onTheBody))
                .filter(rule -> !NextChecks.isLeftOutPastATestOfState(rule, path));
        return broken.map(rule -> when.map(condition -> rule.toBuilder().onlyWhen(condition).build()).orElse(rule));
    }

    // A field needed only on a path that tests it is sent, as a null check under parameterExists("x"), can't be
    // needed: left out, the path isn't taken
    private static boolean isGuarded(final Rule rule, final List<Compared> onTheBody) {
        return rule.is(RuleKind.REQUIRED) && onTheBody.stream()
                .skip(1)
                .anyMatch(check -> check.getPath().equals(rule.getFieldPath().getText()) && NextChecks.isSent(check));
    }

    // A field sent on the way to the failure isn't taken only where its check is the path's nearest of all, under a
    // test that another is sent: past a check of anything else, the failure is that check's
    private Optional<Rule> met(final Compared check, final Optional<Condition> when) {
        if (NextChecks.isSent(check)) {
            return when.map(ignored -> rule(check, RuleKind.NOT_TAKEN, Collections.emptyList()));
        }
        return met(check);
    }

    private Optional<Rule> met(final Compared check) {
        if (check.getTrueFor() != null && "false".equals(check.getConstant())) {
            final RuleKind kind = "==".equals(check.getOperator()) ? RuleKind.ENUM : RuleKind.NOT;
            return Optional.of(rule(check, kind, check.getTrueFor()));
        }
        return kindOf(check).map(kind -> rule(check, kind,
                NextChecks.isTest(check) ? testedValues(check) : Collections.singletonList(check.getConstant())));
    }

    private Rule rule(final Compared check, final RuleKind kind, final List<String> values) {
        return Rule.builder().fieldPath(check.getPath()).kind(kind).values(values).source(RuleSource.BYTECODE)
                .readAt(where).build();
    }

    private static Optional<RuleKind> kindOf(final Compared check) {
        if (NextChecks.isTest(check)) {
            return tested(check);
        }
        final Optional<RuleKind> bound = Optional.ofNullable(BOUNDS.get(check.getOperator()));
        if (check.getCalls().contains("length")) {
            return bound.map(LENGTHS::get);
        }
        return check.getCalls().isEmpty() ? bound : Optional.empty();
    }

    // A failure where a value is null, or a test by the field's name, such as has("x"), is false: the field is needed.
    // A boolean read by a name that fails when false must be true, and one that fails when true must be false
    private static Optional<RuleKind> tested(final Compared check) {
        if (!check.getCalls().isEmpty()) {
            return Optional.empty();
        }
        final boolean failsWhenMissing = "==".equals(check.getOperator());
        if ("null".equals(check.getConstant()) || NextChecks.isPresence(check)) {
            return failsWhenMissing ? Optional.of(RuleKind.REQUIRED) : Optional.empty();
        }
        return Optional.of(RuleKind.ENUM);
    }

    private static List<String> testedValues(final Compared check) {
        final boolean booleanValue = "false".equals(check.getConstant()) && !NextChecks.isPresence(check);
        return booleanValue ? Collections.singletonList(String.valueOf("==".equals(check.getOperator())))
                : Collections.emptyList();
    }

    private static Map<String, RuleKind> keywordsBroken() {
        final Map<String, RuleKind> bounds = new HashMap<>();
        bounds.put("<", RuleKind.MINIMUM);
        bounds.put("<=", RuleKind.EXCLUSIVE_MINIMUM);
        bounds.put(">", RuleKind.MAXIMUM);
        bounds.put(">=", RuleKind.EXCLUSIVE_MAXIMUM);
        bounds.put("==", RuleKind.NOT);
        bounds.put("!=", RuleKind.ENUM);
        return bounds;
    }

    // A bound on a value's length: an exclusive one has no length kind, and gives no rule
    private static Map<RuleKind, RuleKind> lengthKinds() {
        final Map<RuleKind, RuleKind> lengths = new EnumMap<>(RuleKind.class);
        lengths.put(RuleKind.MINIMUM, RuleKind.MIN_LENGTH);
        lengths.put(RuleKind.MAXIMUM, RuleKind.MAX_LENGTH);
        return lengths;
    }

    /**
     * @param rules the rules each path to a method's error sites gave
     * @return the same, a rule given under no condition on one path, or both while a field is sent and while it
     *     isn't, held always: a field needed whichever way an earlier check went is needed
     */
    public static List<Rule> heldEitherWay(final List<Rule> rules) {
        return NextChecks.heldEitherWay(rules);
    }
}
