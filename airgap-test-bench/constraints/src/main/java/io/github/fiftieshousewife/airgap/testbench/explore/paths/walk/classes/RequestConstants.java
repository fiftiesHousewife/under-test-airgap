package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import java.util.HashSet;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** The text constants a request's handler and the methods it calls, a few calls deep, load. */
public final class RequestConstants {

    private static final int DEEPEST = 4;

    private final ClassIndex classes;
    private final Set<String> found = new HashSet<>();

    public RequestConstants(final ClassIndex classes) {
        this.classes = classes;
    }

    /** Reads the constants again, from a new handler. */
    public void readFrom(final String owner, final String name, final String desc) {
        found.clear();
        from(classes.method(owner, name, desc), 0);
    }

    /** @return whether the handler loads each of the texts; never for none */
    public boolean containsAll(final Set<String> texts) {
        return texts != null && found.containsAll(texts);
    }

    private void from(final MethodNode m, final int depth) {
        if (m == null || depth > DEEPEST) {
            return;
        }
        for (final AbstractInsnNode in : m.instructions) {
            read(in, depth);
        }
    }

    private void read(final AbstractInsnNode in, final int depth) {
        final Object constant = constantOf(in);
        if (constant instanceof String) {
            found.add((String) constant);
        }
        if (isCallIntoApplication(in)) {
            final MethodInsnNode mi = (MethodInsnNode) in;
            from(classes.method(mi.owner, mi.name, mi.desc), depth + 1);
        }
    }

    private Object constantOf(final AbstractInsnNode in) {
        if (in instanceof LdcInsnNode) {
            return ((LdcInsnNode) in).cst;
        }
        final boolean read = in instanceof FieldInsnNode && in.getOpcode() == Opcodes.GETSTATIC;
        return read ? classes.constantValue(((FieldInsnNode) in).owner, ((FieldInsnNode) in).name) : null;
    }

    private boolean isCallIntoApplication(final AbstractInsnNode in) {
        return in instanceof MethodInsnNode && classes.names().contains(((MethodInsnNode) in).owner)
                && !"<init>".equals(((MethodInsnNode) in).name);
    }
}
