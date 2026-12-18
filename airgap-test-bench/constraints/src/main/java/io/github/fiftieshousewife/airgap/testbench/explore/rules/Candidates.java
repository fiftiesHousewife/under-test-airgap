package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

// The values to send a field: those of its closed set it holds as values to try too, then the rest of its closed set,
// then its other values to try, each once, leaving out each value refused. The
// value the body holds is left out too when a closed set the code showed leaves it out, as the code compared it with
// that set; a set from the API document doesn't show that. When the code refuses the value held and nothing else is
// left, the value next to it is sent: the next whole number not refused, or the other of true and false
final class Candidates {

    private static final Pattern WHOLE_NUMBER = Pattern.compile("-?\\d+");
    private static final int MOST_STEPS = 100;
    private final List<String> closedSet;
    private final boolean closedByTheCode;
    private final List<String> refused;

    Candidates(final Optional<Rule> closed, final Optional<Rule> refusing) {
        this.closedSet = closed.map(Rule::getValues).orElse(Collections.emptyList());
        this.closedByTheCode = closed.filter(rule -> rule.getEvidence().firmness() == 0).isPresent();
        this.refused = refusing.map(Rule::getValues).orElse(Collections.emptyList());
    }

    List<String> with(final Optional<Rule> examples, final String held) {
        final Set<String> values = new LinkedHashSet<>();
        examples.ifPresent(rule -> closedSet.stream().filter(rule.getValues()::contains).forEach(values::add));
        values.addAll(closedSet);
        examples.ifPresent(rule -> values.addAll(rule.getValues()));
        values.removeAll(refused);
        if (closedByTheCode && !closedSet.contains(held)) {
            values.remove(held);
        }
        if (values.isEmpty() && refused.contains(held)) {
            next(held).ifPresent(values::add);
        }
        return new ArrayList<>(values);
    }

    private Optional<String> next(final String held) {
        if ("true".equals(held) || "false".equals(held)) {
            return Optional.of(String.valueOf(!Boolean.parseBoolean(held))).filter(other -> !refused.contains(other));
        }
        return held != null && WHOLE_NUMBER.matcher(held).matches() ? nextNumber(new BigDecimal(held))
                : Optional.empty();
    }

    private Optional<String> nextNumber(final BigDecimal held) {
        BigDecimal value = held;
        for (int step = 0; step < MOST_STEPS; step++) {
            value = value.add(BigDecimal.ONE);
            if (!refused.contains(value.toPlainString())) {
                return Optional.of(value.toPlainString());
            }
        }
        return Optional.empty();
    }
}
