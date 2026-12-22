package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.OpcodeNames;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// Each instruction of a method in order: a return keeps what is returned, a store in the method's own field keeps
// what is stored, and a call or lambda goes to the parts that follow it
final class Steps {

    private static final String PERSISTENCE_SET = "_persistence_set_";

    private final MethodWalk w;
    private final Definitions values = new Definitions();
    private boolean returnsThis;

    Steps(final MethodWalk w) {
        this.w = w;
    }

    Steps walked() {
        int i = 0;
        final int most = w.g.limits.getPaths();
        for (; i < w.m.instructions.size() && w.paths.size() < most; i++) {
            step(i);
        }
        if (i < w.m.instructions.size()) {
            w.reached("paths", most, String.format(Locale.ROOT,
                    "instructions %d to %d not read", i, w.m.instructions.size() - 1));
        }
        return this;
    }

    boolean isThis() {
        return returnsThis;
    }

    Term returned() {
        return values.terms.isEmpty() ? new Unknown("void") : values.merged(w.values);
    }

    private void step(final int i) {
        if (!w.flow.isLive(i)) {
            return;
        }
        final AbstractInsnNode in = w.m.instructions.get(i);
        if (OpcodeNames.between(in.getOpcode(), Opcodes.IRETURN, Opcodes.ARETURN)) {
            returned(i);
        } else {
            instruction(i, in);
        }
    }

    private void returned(final int i) {
        final Term r = w.values.top(i, 0);
        if (r.equals(MethodWalk.THIS) && !w.isStatic()) {
            returnsThis = true;
        }
        values.add(r, i);
    }

    private void instruction(final int i, final AbstractInsnNode in) {
        if (in.getOpcode() == Opcodes.PUTFIELD) {
            store(i, ((FieldInsnNode) in).name);
        } else if (in instanceof MethodInsnNode) {
            invoked(i, (MethodInsnNode) in);
        } else if (in instanceof InvokeDynamicInsnNode && w.g.summaries.readingPaths) {
            w.lifting.lambda(i, (InvokeDynamicInsnNode) in);
        }
    }

    private void invoked(final int i, final MethodInsnNode mi) {
        if (isPersistenceSet(i, mi)) {
            w.storedSoFar.put(mi.name.substring(PERSISTENCE_SET.length()), w.values.top(i, 0));
        } else if (w.g.summaries.readingPaths) {
            w.callSites.call(i, mi);
        } else if ("<init>".equals(mi.name)) {
            superCall(i, mi);
        }
    }

    // A woven entity's setter of its own field
    private boolean isPersistenceSet(final int i, final MethodInsnNode mi) {
        return mi.name.startsWith(PERSISTENCE_SET) && Type.getArgumentTypes(mi.desc).length == 1
                && w.values.top(i, 1).equals(MethodWalk.THIS);
    }

    // A constructor's call of its class's super constructor, whose arguments a subclass's walk reads
    private void superCall(final int i, final MethodInsnNode mi) {
        if (w.callSites.isSuperCall(w.values.top(i, Type.getArgumentTypes(mi.desc).length), mi)) {
            w.superArgs = w.values.args(i, mi.desc);
            w.superDesc = mi.desc;
        }
    }

    private void store(final int i, final String field) {
        if (w.values.top(i, 1).equals(MethodWalk.THIS)) {
            w.storedSoFar.put(field, w.values.top(i, 0));
        }
    }

    // The different values a place may hold, each with the instructions that set it, kept to a few
    static final class Definitions {

        final List<Term> terms = new ArrayList<>();
        final List<List<Integer>> at = new ArrayList<>();

        void add(final Term value, final int where) {
            final int k = terms.indexOf(value);
            if (k >= 0) {
                at.get(k).add(where);
            } else {
                terms.add(value);
                at.add(new ArrayList<>(Collections.singletonList(where)));
            }
        }

        Term merged(final Values values) {
            return terms.size() == 1 ? terms.get(0) : values.gated(terms, at);
        }
    }
}
