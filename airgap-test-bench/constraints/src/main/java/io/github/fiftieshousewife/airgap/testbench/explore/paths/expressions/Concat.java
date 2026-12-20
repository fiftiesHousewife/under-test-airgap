package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.Value;

/**
 * Text joined from parts by the JDK's string concatenation: its recipe, constant text with a {@code \u0001} where each
 * part goes, and the parts in order.
 */
@Value
@EqualsAndHashCode(cacheStrategy = EqualsAndHashCode.CacheStrategy.LAZY)
public class Concat implements Expression {

    public static final char PART = '\u0001';
    String recipe;
    List<Expression> parts;

    @Getter(value = AccessLevel.PRIVATE, lazy = true)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    boolean readingParameters = parts.stream().anyMatch(Expression::readsParameters);

    /**
     * @param recipe the constant text, with a {@code \u0001} for each part
     * @param parts the parts, in order
     */
    public Concat(final String recipe, final List<Expression> parts) {
        this.recipe = recipe;
        this.parts = Collections.unmodifiableList(new ArrayList<>(parts));
    }

    @Override
    public int size() {
        return 1 + parts.stream().mapToInt(Expression::size).sum();
    }

    @Override
    public boolean readsParameters() {
        return isReadingParameters();
    }

    @Override
    public Expression substituted(final Substitution actual) {
        return new Concat(recipe, parts.stream().map(part -> part.with(actual)).collect(Collectors.toList()));
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "concat(%s)", Texts.of(this));
    }
}
