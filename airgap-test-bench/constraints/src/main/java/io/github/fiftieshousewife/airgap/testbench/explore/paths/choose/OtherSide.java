package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.Parts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdicts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// What a field is compared with, where that is decided for the body: the other side of a condition, or of a call on
// one value with another, such as a date parsed from the field and checked against a row's date. It suggests that
// value and the values either side
final class OtherSide {

    private final Verdicts verdicts;

    OtherSide(final Verdicts verdicts) {
        this.verdicts = verdicts;
    }

    List<Object> values(final Condition condition, final FieldPath field) {
        final List<Object> values = new ArrayList<>();
        for (final List<Expression> pair : pairsIn(condition)) {
            values.addAll(ofOther(pair.get(0), pair.get(1), field));
            values.addAll(ofOther(pair.get(1), pair.get(0), field));
        }
        return values;
    }

    private static List<List<Expression>> pairsIn(final Condition condition) {
        final List<List<Expression>> pairs = new ArrayList<>();
        if (condition.getRight() != null) {
            pairs.add(Arrays.asList(condition.getLeft(), condition.getRight()));
        }
        for (final Expression part : Parts.of(condition)) {
            if (part instanceof CallOf && isOnOneValue((CallOf) part)) {
                pairs.add(Arrays.asList(((CallOf) part).getReceiver(), ((CallOf) part).getArguments().get(0)));
            }
        }
        return pairs;
    }

    private static boolean isOnOneValue(final CallOf call) {
        return call.getReceiver() != null && call.getArguments().size() == 1;
    }

    private List<Object> ofOther(final Expression reading, final Expression other, final FieldPath field) {
        if (!reads(reading, field) || reads(other, field)) {
            return new ArrayList<>();
        }
        return verdicts.valueOf(other).held()
                .map(held -> Suggested.by(new Constant(held), field))
                .orElse(new ArrayList<>());
    }

    private static boolean reads(final Expression side, final FieldPath field) {
        return Parts.within(side).stream().anyMatch(part -> FieldPath.of(part).filter(field::equals).isPresent());
    }
}
