package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.List;
import java.util.function.UnaryOperator;
import lombok.Builder;
import lombok.Getter;

@Builder(toBuilder = true)
@Getter
@SuppressWarnings("serial")
public final class LambdaOf extends Term {

    private static final long serialVersionUID = 1L;
    private final String owner;
    private final String name;
    private final String descriptor;
    private final boolean isStatic;
    private final List<Term> captured;

    @Override
    public Term withParts(final UnaryOperator<Term> f) {
        final List<Term> c = Branches.each(captured, x -> part(f, x));
        return c == captured ? this : toBuilder().captured(c).build();
    }

    @Override
    public boolean equals(final Object o) {
        if (o == this) {
            return true;
        }
        return o instanceof LambdaOf && same((LambdaOf) o);
    }

    private boolean same(final LambdaOf l) {
        return sameMethod(l) && l.isStatic == isStatic && l.captured.equals(captured);
    }

    private boolean sameMethod(final LambdaOf l) {
        return l.owner.equals(owner) && l.name.equals(name) && l.descriptor.equals(descriptor);
    }

    @Override
    public int hashCode() {
        return Terms.hashOf(owner, name, descriptor, isStatic, captured);
    }

    @Override
    public String toString() {
        return "lambda " + Terms.simple(owner) + "." + name;
    }
}
