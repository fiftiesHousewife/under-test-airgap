package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;

@Builder(toBuilder = true)
@Getter
@SuppressWarnings("serial")
public final class CallTo extends Term {

    private static final long serialVersionUID = 1L;
    private final String owner;
    private final String name;
    private final String descriptor;
    private final Term receiver;
    private final List<Term> arguments;
    @Getter(value = AccessLevel.PRIVATE, lazy = true)
    private final int hash = Objects.hash(owner, name, descriptor, receiver, arguments);

    @Override
    public boolean equals(final Object o) {
        return o == this || o instanceof CallTo && same((CallTo) o);
    }

    private boolean same(final CallTo c) {
        return c.getHash() == getHash() && sameMethod(c) && Objects.equals(receiver, c.receiver)
                && arguments.equals(c.arguments);
    }

    private boolean sameMethod(final CallTo c) {
        return name.equals(c.name) && owner.equals(c.owner) && descriptor.equals(c.descriptor);
    }

    @Override
    public int hashCode() {
        return getHash();
    }

    @Override
    public String toString() {
        return (receiver != null ? receiver + "." : Terms.simple(owner) + ".") + name
                + arguments.stream().map(String::valueOf).collect(Collectors.joining(", ", "(", ")"));
    }
}
