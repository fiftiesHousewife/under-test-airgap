package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.objects.MadeUnchanged;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.StaticRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Constants;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.LibraryTerms;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import lombok.AllArgsConstructor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// What a class's static initializer sets: a constant's field, as an enum constant's value, its constructor's argument
// stored there; and a static field's last term set, where it holds only constants and calls outside the application
final class ConstantFields {

    private final Walker walker;
    private final String owner;

    ConstantFields(final Walker walker, final String owner) {
        this.walker = walker;
        this.owner = owner;
    }

    Term of(final String constant, final String field) {
        final Scan scan = scan(field);
        return scan == null ? null : IntStream.range(0, scan.w.m.instructions.size())
                .filter(i -> scan.isPutOf(i, constant))
                .mapToObj(scan::storedBy)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    Term valueOf(final String field) {
        final Scan scan = scan(null);
        final int put = scan == null ? -1 : IntStream.range(0, scan.w.m.instructions.size())
                .filter(i -> scan.isPutOf(i, field))
                .reduce((ignoredFirst, last) -> last)
                .orElse(-1);
        if (put < 0 || !new MadeUnchanged(walker.classes, walker.classes.node(owner), scan.w.flow).at(put)) {
            return null;
        }
        final Term set = scan.w.values.top(put, 0);
        return new LibraryTerms(walker.classes.names()::contains, ignoredSlot -> false).computes(set) ? set : null;
    }

    private Scan scan(final String field) {
        final MethodNode clinit = walker.method(owner, "<clinit>", "()V");
        if (clinit == null) {
            return null;
        }
        final MethodWalk w = new MethodWalk(walker, new MethodWalk.Walked(owner, clinit), 1);
        try {
            w.prepare();
        } catch (AnalyzerException unread) {
            return null;
        }
        return new Scan(w, field);
    }

    // One static initializer, walked, read for the value a constructor stores in one field
    @AllArgsConstructor
    private final class Scan {
        private final MethodWalk w;
        private final String field;

        boolean isPutOf(final int i, final String constant) {
            return w.m.instructions.get(i).getOpcode() == Opcodes.PUTSTATIC && w.flow.isLive(i)
                    && isOf((FieldInsnNode) w.m.instructions.get(i), constant);
        }

        private boolean isOf(final FieldInsnNode put, final String constant) {
            return put.name.equals(constant) && put.owner.equals(owner);
        }

        // The value the last constructor making the constant, before it is set, stores in the field
        Term storedBy(final int i) {
            final Made made = Constants.madeBy(w.values.top(i, 0));
            Term found = null;
            for (int j = 0; made != null && j < i; j++) {
                final Term stored = makes(j, made) ? stored(j, (MethodInsnNode) w.m.instructions.get(j)) : null;
                found = stored != null ? stored : found;
            }
            return found;
        }

        private boolean makes(final int j, final Made made) {
            final AbstractInsnNode in = w.m.instructions.get(j);
            return in instanceof MethodInsnNode && w.flow.isLive(j) && isInitOf((MethodInsnNode) in, j, made);
        }

        private boolean isInitOf(final MethodInsnNode init, final int j, final Made made) {
            return "<init>".equals(init.name)
                    && made.equals(Constants.madeBy(w.values.top(j, Type.getArgumentTypes(init.desc).length)));
        }

        private Term stored(final int j, final MethodInsnNode init) {
            final MethodRef constructor = new MethodRef(init.owner, init.name, init.desc);
            final Term stored = walker.summary(constructor, 1).getStores().get(field);
            if (stored instanceof Param) {
                return w.values.actuals(j, init.desc, false).get(((Param) stored).getSlot());
            }
            return stored instanceof Const ? stored : null;
        }
    }

    // Each constant's field and static field read once, one being read is none
    static final class Cache {
        private final Walker walker;
        private final Map<String, Term> read = new HashMap<>();

        Cache(final Walker walker) {
            this.walker = walker;
        }

        Term staticValue(final String owner, final String field) {
            final Term found = cached(owner + "#" + field, () -> new ConstantFields(walker, owner).valueOf(field));
            return found != null ? found : new StaticRead(owner, field);
        }

        Term of(final String owner, final String constant, final String field) {
            final String key = String.join(".", owner, constant, field);
            final Term found = cached(key, () -> new ConstantFields(walker, owner).of(constant, field));
            return found instanceof Const ? found : null;
        }

        private Term cached(final String key, final Supplier<Term> reading) {
            if (!read.containsKey(key)) {
                read.put(key, null);
                read.put(key, reading.get());
            }
            return read.get(key);
        }
    }
}
