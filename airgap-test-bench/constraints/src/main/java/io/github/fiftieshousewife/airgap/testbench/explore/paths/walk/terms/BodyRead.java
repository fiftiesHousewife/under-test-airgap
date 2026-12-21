package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.Objects;
import java.util.function.UnaryOperator;
import lombok.AccessLevel;
import lombok.Getter;

@Getter
public final class BodyRead extends Term {

    private static final long serialVersionUID = 2L;
    private final Term name;
    private final Term parent;
    private final String how;
    @Getter(AccessLevel.NONE)
    private final int hash;

    public BodyRead(final Term name, final Term parent, final String how) {
        this.name = name;
        this.parent = parent;
        this.how = how;
        this.hash = Terms.hashOf(name, parent, how);
    }

    @Override
    public Term withParts(final UnaryOperator<Term> f) {
        final Term n = part(f, name);
        final Term p = part(f, parent);
        return n == name && p == parent ? this : new BodyRead(n, p, how);
    }

    @Override
    public boolean equals(final Object o) {
        return o == this || o instanceof BodyRead && same((BodyRead) o);
    }

    private boolean same(final BodyRead b) {
        return b.hash == hash && Objects.equals(b.name, name) && Objects.equals(b.parent, parent) && b.how.equals(how);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return "body[" + BodyPaths.path(this) + "]" + ("has".equals(how) ? ".present" : "");
    }
}
