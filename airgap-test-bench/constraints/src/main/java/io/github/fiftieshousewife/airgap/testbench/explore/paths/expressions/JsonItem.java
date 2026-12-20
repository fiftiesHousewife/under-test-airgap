package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.Locale;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.Value;

/** Any item of a JSON array: what a loop over the array, or a read of one index, holds. */
@Value
@EqualsAndHashCode(cacheStrategy = EqualsAndHashCode.CacheStrategy.LAZY)
public class JsonItem implements Expression {

    Expression array;

    @Getter(value = AccessLevel.PRIVATE, lazy = true)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    boolean readingParameters = array.readsParameters();

    @Override
    public int size() {
        return 1 + array.size();
    }

    @Override
    public boolean readsParameters() {
        return isReadingParameters();
    }

    @Override
    public Expression substituted(final Substitution actual) {
        return new JsonItem(array.with(actual));
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%s[]", array);
    }
}
