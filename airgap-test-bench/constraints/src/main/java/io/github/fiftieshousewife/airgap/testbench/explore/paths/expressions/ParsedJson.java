package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.Locale;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.Value;

/** A JSON document parsed from text, such as the request's body. */
@Value
@EqualsAndHashCode(cacheStrategy = EqualsAndHashCode.CacheStrategy.LAZY)
public class ParsedJson implements Expression {

    Expression text;

    @Getter(value = AccessLevel.PRIVATE, lazy = true)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    boolean readingParameters = text.readsParameters();

    @Override
    public int size() {
        return 1 + text.size();
    }

    @Override
    public boolean readsParameters() {
        return isReadingParameters();
    }

    @Override
    public Expression substituted(final Substitution actual) {
        return new ParsedJson(text.with(actual));
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "json(%s)", text);
    }
}
