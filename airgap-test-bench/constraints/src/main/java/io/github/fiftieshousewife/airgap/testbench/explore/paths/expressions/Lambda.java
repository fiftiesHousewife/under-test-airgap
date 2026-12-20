package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.Value;

/**
 * A lambda or a method reference: the method that is its body, by class, name and descriptor, whether that method is
 * static, and the values it captured, which are its body's first parameters.
 */
@Value
@EqualsAndHashCode(cacheStrategy = EqualsAndHashCode.CacheStrategy.LAZY)
@Builder(toBuilder = true)
public class Lambda implements Expression {

    String owner;
    String name;
    String descriptor;
    boolean bodyStatic;
    @Builder.Default List<Expression> captured = Collections.emptyList();

    @Getter(value = AccessLevel.PRIVATE, lazy = true)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    boolean readingParameters = captured.stream().anyMatch(Expression::readsParameters);

    /** @return the captured values, which the builder may have been given as any list */
    public List<Expression> getCaptured() {
        return Collections.unmodifiableList(new ArrayList<>(captured));
    }

    @Override
    public int size() {
        return 1 + captured.stream().mapToInt(Expression::size).sum();
    }

    @Override
    public boolean readsParameters() {
        return isReadingParameters();
    }

    @Override
    public Expression substituted(final Substitution actual) {
        return toBuilder()
                .captured(captured.stream().map(each -> each.with(actual)).collect(Collectors.toList()))
                .build();
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "lambda %s.%s", Texts.simple(owner), name);
    }
}
