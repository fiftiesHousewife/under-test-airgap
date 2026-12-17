package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Evidence;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The rule a request breaks on one path to an error site: the path's nearest check of a field of the body, read as
 * what the body must meet instead, such as {@code minimum 1} where {@code type < 1} throws; checks of anything else,
 * such as a builder's own setting, are passed over. Where the next check of a field tests another for a value, the
 * rule holds only when that field is sent it, or, where it tests only that the other is sent, whenever it is. A field
 * whose sending fails while another is sent isn't taken beside it, and one needed only under a test that it is sent
 * isn't needed. A check failing where two fields differ makes the
 * first {@code sameAs} the second.
 */
public final class PathRules {

    private static final Map<String, String> BOUNDS = keywordsBroken();
    private static final Pattern PRESENCE = Pattern.compile("^(?:has|contains)(?![a-z])|(?:[eE]xists|[pP]resent)$");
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
        final Optional<Condition> when = onTheBody.size() > 1 ? condition(onTheBody.get(1))
                .filter(condition -> !condition.getPath().equals(onTheBody.get(0).getPath())) : Optional.empty();
        final boolean nearest = !path.isEmpty() && Compared.of(path.get(0)).isPresent();
        final Optional<Rule> broken = onTheBody.isEmpty() ? Optional.empty()
                : met(onTheBody.get(0), when.filter(ignored -> nearest)).filter(rule -> !isGuarded(rule, onTheBody));
        return broken.map(rule -> when.map(condition -> rule.toBuilder().when(condition).build()).orElse(rule));
    }

    // A field needed only on a path that tests it is sent, as a null check under parameterExists("x"), can't be
    // needed: left out, the path isn't taken
    private static boolean isGuarded(final Rule rule, final List<Compared> onTheBody) {
        return "required".equals(rule.getKeyword()) && onTheBody.stream()
                .skip(1)
                .anyMatch(check -> check.getPath().equals(rule.getPath()) && isSent(check));
    }

    // The next check, where it tests a field for a value or for being sent: a rule on another field holds only then
    static Optional<Condition> condition(final Compared check) {
        if (isValueSent(check)) {
            return Optional.of(new Condition(check.getPath(), Collections.singletonList(check.getConstant())));
        }
        return isSent(check) ? Optional.of(Condition.sent(check.getPath())) : Optional.empty();
    }

    // A field sent on the way to the failure isn't taken only where its check is the path's nearest of all, under a
    // test that another is sent: past a check of anything else, the failure is that check's
    private Optional<Rule> met(final Compared check, final Optional<Condition> when) {
        if (isSent(check)) {
            return when.map(ignored -> rule(check, CreateRules.NOT_TAKEN, Collections.emptyList()));
        }
        return met(check);
    }

    private Optional<Rule> met(final Compared check) {
        return keyword(check).map(keyword -> rule(check, keyword,
                isTest(check) ? testedValues(check) : Collections.singletonList(check.getConstant())));
    }

    private Rule rule(final Compared check, final String keyword, final List<String> values) {
        return Rule.builder().path(check.getPath()).keyword(keyword).values(values).evidence(Evidence.BYTECODE)
                .where(where).build();
    }

    private static Optional<String> keyword(final Compared check) {
        if (isTest(check)) {
            return tested(check);
        }
        final Optional<String> bound = Optional.ofNullable(BOUNDS.get(check.getOperator()));
        if (check.getCalls().contains("length")) {
            return bound.filter(word -> word.endsWith("imum")).map(word -> word.replace("imum", "Length"));
        }
        return check.getCalls().isEmpty() ? bound : Optional.empty();
    }

    // A failure where a value is null, or a test by the field's name, such as has("x"), is false: the field is needed.
    // A boolean read by a name that fails when false must be true, and one that fails when true must be false
    private static Optional<String> tested(final Compared check) {
        if (!check.getCalls().isEmpty()) {
            return Optional.empty();
        }
        final boolean failsWhenMissing = "==".equals(check.getOperator());
        if ("null".equals(check.getConstant()) || isPresence(check)) {
            return failsWhenMissing ? Optional.of("required") : Optional.empty();
        }
        return Optional.of("enum");
    }

    private static boolean isPresence(final Compared check) {
        return check.getReader() != null && PRESENCE.matcher(check.getReader()).find();
    }

    private static List<String> testedValues(final Compared check) {
        final boolean booleanValue = "false".equals(check.getConstant()) && !isPresence(check);
        return booleanValue ? Collections.singletonList(String.valueOf("==".equals(check.getOperator())))
                : Collections.emptyList();
    }

    private static boolean isTest(final Compared check) {
        return "null".equals(check.getConstant()) || "false".equals(check.getConstant());
    }

    // Whether the path goes on only while the field is sent: not null, or a test by its name, such as has("x"), true
    private static boolean isSent(final Compared check) {
        final boolean present = "null".equals(check.getConstant()) || isPresence(check);
        return present && "!=".equals(check.getOperator()) && check.getCalls().isEmpty();
    }

    private static boolean isValueSent(final Compared check) {
        return "==".equals(check.getOperator()) && check.getCalls().isEmpty() && !isTest(check);
    }

    private static Map<String, String> keywordsBroken() {
        final Map<String, String> bounds = new HashMap<>();
        bounds.put("<", "minimum");
        bounds.put("<=", "exclusiveMinimum");
        bounds.put(">", "maximum");
        bounds.put(">=", "exclusiveMaximum");
        bounds.put("==", "not");
        bounds.put("!=", "enum");
        return bounds;
    }
}
