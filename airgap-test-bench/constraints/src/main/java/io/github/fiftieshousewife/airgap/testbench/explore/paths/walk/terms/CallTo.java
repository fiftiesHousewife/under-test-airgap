package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import org.objectweb.asm.Type;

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

    /** @return each argument by the slot the called method reads it from, its receiver at 0 where it has one */
    public Map<Integer, Term> actuals() {
        final Map<Integer, Term> actual = new HashMap<>();
        int slot = 0;
        if (receiver != null) {
            actual.put(slot++, receiver);
        }
        final Type[] types = Type.getArgumentTypes(descriptor);
        for (int k = 0; k < arguments.size() && k < types.length; k++) {
            actual.put(slot, arguments.get(k));
            slot += types[k].getSize();
        }
        return actual;
    }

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
