package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.Value;

/**
 * A lambda or a method reference: the method that is its body, by class, name and descriptor, whether that method is
 * static, and the values it captured, which are its body's first parameters.
 */
@Value
@Builder(toBuilder = true)
public class Lambda implements Expression {

    String owner;
    String name;
    String descriptor;
    boolean bodyStatic;
    @Builder.Default List<Expression> captured = Collections.emptyList();

    /** @return the captured values, which the builder may have been given as any list */
    public List<Expression> getCaptured() {
        return Collections.unmodifiableList(new ArrayList<>(captured));
    }

    @Override
    public int size() {
        return 1 + captured.stream().mapToInt(Expression::size).sum();
    }

    @Override
    public Expression with(final Substitution actual) {
        return toBuilder()
                .captured(captured.stream().map(each -> each.with(actual)).collect(Collectors.toList()))
                .build();
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "lambda %s.%s", Names.simple(owner), name);
    }
}
