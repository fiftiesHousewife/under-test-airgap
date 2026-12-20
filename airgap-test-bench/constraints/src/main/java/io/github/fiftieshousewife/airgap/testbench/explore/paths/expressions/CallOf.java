package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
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

/** A call's result, kept as the call: the method, by its class, name and descriptor, what it is called on, if not a
 * static method, and its arguments. */
@Value
@EqualsAndHashCode(cacheStrategy = EqualsAndHashCode.CacheStrategy.LAZY)
@Builder(toBuilder = true)
@SuppressFBWarnings(value = "EI_EXPOSE_REP",
        justification = "An expression is never changed once built, and the explorer shares its arguments rather than"
                + " copy them")
public class CallOf implements Expression {

    String owner;
    String name;
    String descriptor;
    Expression receiver;
    List<Expression> arguments;

    @Getter(value = AccessLevel.PRIVATE, lazy = true)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    boolean readingParameters = receiver != null && receiver.readsParameters()
            || arguments.stream().anyMatch(Expression::readsParameters);

    /** @return the arguments, a copy the builder made of the list it was given */
    public List<Expression> getArguments() {
        return arguments;
    }

    @Override
    public int size() {
        return 1 + (receiver == null ? 0 : receiver.size()) + arguments.stream().mapToInt(Expression::size).sum();
    }

    @Override
    public boolean readsParameters() {
        return isReadingParameters();
    }

    @Override
    public Expression substituted(final Substitution actual) {
        return actual.called(toBuilder()
                .receiver(receiver == null ? null : receiver.with(actual))
                .arguments(arguments.stream().map(argument -> argument.with(actual)).collect(Collectors.toList()))
                .build());
    }

    @Override
    public String toString() {
        final String called = receiver == null ? Texts.simple(owner) : receiver.toString();
        return String.format(Locale.ROOT, "%s.%s(%s)", called, name,
                arguments.stream().map(String::valueOf).collect(Collectors.joining(", ")));
    }

    /**
     * Builds one, keeping a copy of the arguments it is given, as they are hashed once and kept. Lombok's build()
     * reads the arguments, which PMD doesn't see.
     */
    public static class CallOfBuilder {

        @SuppressWarnings({"PMD.UnusedPrivateField", "PMD.AvoidFieldNameMatchingMethodName"})
        private List<Expression> arguments = Collections.emptyList();

        /**
         * @param given the arguments, in any list
         * @return this builder
         */
        public CallOfBuilder arguments(final List<Expression> given) {
            this.arguments = Collections.unmodifiableList(new ArrayList<>(given));
            return this;
        }
    }
}
