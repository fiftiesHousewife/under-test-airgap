package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.Locale;
import lombok.Value;

/** Any item of a JSON array: what a loop over the array, or a read of one index, holds. */
@Value
public class JsonItem implements Expression {

    Expression array;

    @Override
    public int size() {
        return 1 + array.size();
    }

    @Override
    public Expression with(final Substitution actual) {
        return new JsonItem(array.with(actual));
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%s[]", array);
    }
}
