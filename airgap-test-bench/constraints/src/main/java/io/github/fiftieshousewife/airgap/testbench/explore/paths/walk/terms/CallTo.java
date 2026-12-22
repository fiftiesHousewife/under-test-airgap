package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;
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
        return bySlot(descriptor, receiver, arguments);
    }

    /**
     * @return each value by the slot a method of the descriptor reads it from: the receiver at 0 where there is one,
     *     then each argument; arguments past the descriptor's are left out
     */
    public static Map<Integer, Term> bySlot(final String descriptor, final Term receiver, final List<Term> arguments) {
        final Map<Integer, Term> out = new HashMap<>();
        if (receiver != null) {
            out.put(0, receiver);
        }
        final int[] slots = argumentSlots(descriptor, receiver != null);
        for (int k = 0; k < slots.length && k < arguments.size(); k++) {
            out.put(slots[k], arguments.get(k));
        }
        return out;
    }

    /** @return whether the call is on an application's repository: a class whose name ends {@code Repository} */
    public boolean isOnRepository() {
        return owner.endsWith("Repository") || owner.endsWith("RepositoryWrapper");
    }

    /** @return the slot a method of the descriptor reads each argument from, a long or a double taking two */
    public static int[] argumentSlots(final String descriptor, final boolean hasReceiver) {
        final Type[] types = Type.getArgumentTypes(descriptor);
        final int[] slots = new int[types.length];
        int slot = hasReceiver ? 1 : 0;
        for (int k = 0; k < types.length; k++) {
            slots[k] = slot;
            slot += types[k].getSize();
        }
        return slots;
    }

    @Override
    public Term withParts(final UnaryOperator<Term> f) {
        final Term r = part(f, receiver);
        final List<Term> as = Branches.each(arguments, x -> part(f, x));
        return r == receiver && as == arguments ? this : toBuilder().receiver(r).arguments(as).build();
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
