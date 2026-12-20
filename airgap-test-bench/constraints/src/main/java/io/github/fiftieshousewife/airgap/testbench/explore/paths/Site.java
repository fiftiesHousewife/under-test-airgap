package io.github.fiftieshousewife.airgap.testbench.explore.paths;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Substitution;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Texts;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Value;

/**
 * An error site: an instruction that ends a request in an error, by its method's class, name and line, its index, what
 * it fails with, such as the exception it throws, and the arguments that failure was made with, such as the
 * exception's constructor's.
 */
@Value
@EqualsAndHashCode(cacheStrategy = EqualsAndHashCode.CacheStrategy.LAZY)
@Builder(toBuilder = true)
@SuppressFBWarnings(value = "EI_EXPOSE_REP",
        justification = "A site is never changed once built, and the explorer shares its arguments rather than copy"
                + " them")
public class Site {

    String where;
    int at;
    Expression failure;
    List<Expression> arguments;

    /** @return the arguments, a copy the builder made of the list it was given */
    public List<Expression> getArguments() {
        return arguments;
    }

    /**
     * @return the error code: the text of the first argument that has any constant text; else of the first field of
     *     the failure that has, as an exception's constructor passes its code to its superclass; else none
     */
    public String code() {
        final Stream<Expression> fields = failure instanceof Made ? ((Made) failure).getFields().values().stream()
                : Stream.empty();
        return Stream.concat(arguments.stream(), fields)
                .map(Texts::of)
                .filter(text -> !text.replace("*", "").isEmpty())
                .findFirst()
                .orElse("*");
    }

    /**
     * @param actual the value each parameter of the site's method has where a caller calls it
     * @return the same site, its failure and arguments in the caller's terms
     */
    public Site with(final Substitution actual) {
        return toBuilder().failure(failure.with(actual))
                .arguments(arguments.stream().map(argument -> argument.with(actual)).collect(Collectors.toList()))
                .build();
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%s: %s %s", where, failure, code());
    }

    /**
     * Builds one, keeping a copy of the arguments it is given, as they are hashed once and kept. Lombok's build()
     * reads the arguments, which PMD doesn't see.
     */
    public static class SiteBuilder {

        @SuppressWarnings({"PMD.UnusedPrivateField", "PMD.AvoidFieldNameMatchingMethodName"})
        private List<Expression> arguments = Collections.emptyList();

        /**
         * @param given the arguments, in any list
         * @return this builder
         */
        public SiteBuilder arguments(final List<Expression> given) {
            this.arguments = Collections.unmodifiableList(new ArrayList<>(given));
            return this;
        }
    }
}
