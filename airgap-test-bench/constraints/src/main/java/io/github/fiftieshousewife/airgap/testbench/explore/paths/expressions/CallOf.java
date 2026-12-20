package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.Value;

/** A call's result, kept as the call: the method, by its class, name and descriptor, what it is called on, if not a
 * static method, and its arguments. */
@Value
@Builder(toBuilder = true)
public class CallOf implements Expression {

    String owner;
    String name;
    String descriptor;
    Expression receiver;
    @Builder.Default List<Expression> arguments = Collections.emptyList();

    /** @return the arguments, which the builder may have been given as any list */
    public List<Expression> getArguments() {
        return Collections.unmodifiableList(new ArrayList<>(arguments));
    }

    @Override
    public int size() {
        return 1 + (receiver == null ? 0 : receiver.size()) + arguments.stream().mapToInt(Expression::size).sum();
    }

    @Override
    public Expression with(final Substitution actual) {
        return actual.called(toBuilder()
                .receiver(receiver == null ? null : receiver.with(actual))
                .arguments(arguments.stream().map(argument -> argument.with(actual)).collect(Collectors.toList()))
                .build());
    }

    @Override
    public String toString() {
        final String called = receiver == null ? Names.simple(owner) : receiver.toString();
        return String.format(Locale.ROOT, "%s.%s(%s)", called, name,
                arguments.stream().map(String::valueOf).collect(Collectors.joining(", ")));
    }
}
