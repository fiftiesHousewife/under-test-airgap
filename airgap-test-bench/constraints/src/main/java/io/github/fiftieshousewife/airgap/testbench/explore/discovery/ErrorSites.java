package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

/**
 * A method's error sites, by instruction index: each {@code throw}, and the creation of an object of a type the
 * application gathers its errors in, such as a validation error a builder adds to a list.
 */
public final class ErrorSites {

    private final Set<String> errorTypes;

    /** @param errorTypes the internal names of the types the application gathers errors in */
    public ErrorSites(final Set<String> errorTypes) {
        this.errorTypes = Collections.unmodifiableSet(errorTypes);
    }

    /**
     * @param method a method, with its code
     * @return the index of each error site in it, in order
     */
    public List<Integer> in(final MethodNode method) {
        final List<Integer> sites = new ArrayList<>();
        for (int at = 0; at < method.instructions.size(); at++) {
            if (isSite(method.instructions.get(at))) {
                sites.add(at);
            }
        }
        return sites;
    }

    private boolean isSite(final AbstractInsnNode instruction) {
        return instruction.getOpcode() == Opcodes.ATHROW || instruction.getOpcode() == Opcodes.NEW
                && errorTypes.contains(((TypeInsnNode) instruction).desc);
    }
}
