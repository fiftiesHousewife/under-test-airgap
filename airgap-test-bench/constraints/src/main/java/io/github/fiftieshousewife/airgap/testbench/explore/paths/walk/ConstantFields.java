package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Constants;
import java.util.HashMap;
import java.util.Map;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// A field of a constant a class's static initializer makes, such as an enum constant's value: the argument its
// constructor stores in that field, read from the initializer's call
final class ConstantFields {

    private final Walker walker;
    private final String owner;

    ConstantFields(final Walker walker, final String owner) {
        this.walker = walker;
        this.owner = owner;
    }

    Term of(final String constant, final String field) throws AnalyzerException {
        final MethodNode clinit = walker.method(owner, "<clinit>", "()V");
        if (clinit == null) {
            return null;
        }
        final MethodWalk w = new MethodWalk(walker, new MethodWalk.Walked(owner, clinit), Walker.MAX_DEPTH);
        w.prepare();
        final Scan scan = new Scan(clinit, w, field);
        for (int i = 0; i < clinit.instructions.size(); i++) {
            final Term found = scan.isPutOf(i, constant) ? scan.storedBy(i) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    // One static initializer, walked, read for the value a constructor stores in one field
    private final class Scan {
        private final MethodNode clinit;
        private final MethodWalk w;
        private final String field;

        Scan(final MethodNode clinit, final MethodWalk w, final String field) {
            this.clinit = clinit;
            this.w = w;
            this.field = field;
        }

        boolean isPutOf(final int i, final String constant) {
            final AbstractInsnNode in = clinit.instructions.get(i);
            return in instanceof FieldInsnNode && in.getOpcode() == Opcodes.PUTSTATIC
                    && ((FieldInsnNode) in).name.equals(constant) && w.flow.isLive(i);
        }

        // The value the last constructor making the constant, before it is set, stores in the field
        Term storedBy(final int i) {
            final Made made = Constants.madeBy(w.values.top(i, 0));
            Term found = null;
            for (int j = 0; made != null && j < i; j++) {
                final Term stored = makes(j, made) ? stored(j, (MethodInsnNode) clinit.instructions.get(j)) : null;
                found = stored != null ? stored : found;
            }
            return found;
        }

        private boolean makes(final int j, final Made made) {
            final AbstractInsnNode in = clinit.instructions.get(j);
            return in instanceof MethodInsnNode && w.flow.isLive(j) && isInitOf((MethodInsnNode) in, j, made);
        }

        private boolean isInitOf(final MethodInsnNode init, final int j, final Made made) {
            return "<init>".equals(init.name)
                    && made.equals(Constants.madeBy(w.values.top(j, Type.getArgumentTypes(init.desc).length)));
        }

        private Term stored(final int j, final MethodInsnNode init) {
            final MethodRef constructor = new MethodRef(init.owner, "<init>", init.desc);
            final Term stored = walker.summary(constructor, 1).getStores().get(field);
            if (stored instanceof Param) {
                return w.values.actuals(j, init.desc, false).get(((Param) stored).getSlot());
            }
            return stored instanceof Const ? stored : null;
        }
    }

    // Each constant's field read once; a field that isn't a constant, or is being read, is none
    static final class Cache {

        private final Walker walker;
        private final Map<String, Term> read = new HashMap<>();

        Cache(final Walker walker) {
            this.walker = walker;
        }

        Term of(final String owner, final String constant, final String field) {
            final String key = owner + "." + constant + "." + field;
            if (read.containsKey(key)) {
                return read.get(key);
            }
            read.put(key, null);
            final Term found = constantOf(owner, constant, field);
            read.put(key, found instanceof Const ? found : null);
            return read.get(key);
        }

        private Term constantOf(final String owner, final String constant, final String field) {
            try {
                return new ConstantFields(walker, owner).of(constant, field);
            } catch (AnalyzerException e) {
                return null;
            }
        }
    }
}
