package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.Locale;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.Value;

/** Any member name of a JSON object: what a loop over its keys holds, as a check of unsupported fields reads. */
@Value
@EqualsAndHashCode(cacheStrategy = EqualsAndHashCode.CacheStrategy.LAZY)
public class JsonKey implements Expression {

    Expression object;

    @Getter(value = AccessLevel.PRIVATE, lazy = true)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    boolean readingParameters = object.readsParameters();

    @Override
    public int size() {
        return 1 + object.size();
    }

    @Override
    public boolean readsParameters() {
        return isReadingParameters();
    }

    @Override
    public Expression substituted(final Substitution actual) {
        return new JsonKey(object.with(actual));
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "each key of %s", object);
    }
}
