package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.Locale;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.Value;

/**
 * A read of a member of a JSON object, by the member's name: its value, or whether the object has it. The object is
 * the request's body, or a read of it.
 */
@Value
@EqualsAndHashCode(cacheStrategy = EqualsAndHashCode.CacheStrategy.LAZY)
public class JsonRead implements Expression {

    Expression name;
    Expression object;
    boolean presence;

    @Getter(value = AccessLevel.PRIVATE, lazy = true)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    boolean readingParameters = name.readsParameters() || object.readsParameters();

    @Override
    public int size() {
        return 1 + name.size() + object.size();
    }

    @Override
    public boolean readsParameters() {
        return isReadingParameters();
    }

    @Override
    public Expression substituted(final Substitution actual) {
        return new JsonRead(name.with(actual), object.with(actual), presence);
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, presence ? "%s has %s" : "%s[%s]", object, name);
    }
}
