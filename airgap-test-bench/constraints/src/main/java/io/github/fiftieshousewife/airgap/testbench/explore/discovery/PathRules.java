package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Evidence;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The rule a request breaks on one path to an error site: the path's nearest check, read as what the body must meet
 * instead, such as {@code minimum 1} where {@code type < 1} throws. Where the check before it tests another field for
 * a value, the rule holds only when that field is sent it.
 */
public final class PathRules {

    private static final Map<String, String> BOUNDS = keywordsBroken();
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
        final Optional<Rule> broken = path.isEmpty() ? Optional.empty() : Compared.of(path.get(0)).flatMap(this::met);
        return broken.map(rule -> path.size() > 1 ? Compared.of(path.get(1)).filter(PathRules::isValueSent)
                .map(earlier -> rule.toBuilder().when(new Condition(earlier.getPath(),
                        Collections.singletonList(earlier.getConstant()))).build()).orElse(rule) : rule);
    }

    private Optional<Rule> met(final Compared check) {
        return keyword(check).map(keyword -> Rule.builder().path(check.getPath()).keyword(keyword)
                .values(isTest(check) ? Collections.emptyList() : Collections.singletonList(check.getConstant()))
                .evidence(Evidence.BYTECODE).where(where).build());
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

    // A failure where a value is null, or a test by the field's name, such as has("x"), is false: the field is needed
    private static Optional<String> tested(final Compared check) {
        final boolean failsWhenMissing = "==".equals(check.getOperator()) && check.getCalls().isEmpty();
        return failsWhenMissing ? Optional.of("required") : Optional.empty();
    }

    private static boolean isTest(final Compared check) {
        return "null".equals(check.getConstant()) || "false".equals(check.getConstant());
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
