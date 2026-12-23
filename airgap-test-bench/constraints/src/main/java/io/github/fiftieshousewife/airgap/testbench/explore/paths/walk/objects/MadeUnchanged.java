package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.objects;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.ClassIndex;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Flow;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceValue;

/**
 * Whether a static field holds the object its class's static initializer sets it to, as made: the field is final,
 * the initializer reads it nowhere and changes none of the objects its value is made from, a map filled by puts or a
 * set wrapped after it is filled being changed (see {@link ObjectUses}), and every other method that can read the
 * field only reads it (see {@link FieldReaders}).
 */
public final class MadeUnchanged {

    private final ClassIndex classes;
    private final ClassNode owner;
    private final Flow flow;

    /** @param flow the static initializer's flow, analysed */
    public MadeUnchanged(final ClassIndex classes, final ClassNode owner, final Flow flow) {
        this.classes = classes;
        this.owner = owner;
        this.flow = flow;
    }

    /** @return whether the value the initializer sets at the instruction, a static field's set, is left unchanged */
    public boolean at(final int put) {
        final FieldInsnNode set = (FieldInsnNode) flow.method().instructions.get(put);
        final Optional<FieldNode> field = owner.fields.stream()
                .filter(f -> isFinalNamed(f, set))
                .findFirst();
        if (!field.isPresent() || readsAgain(set)) {
            return false;
        }
        final ObjectUses uses = new ObjectUses(classes, flow);
        final Frame<SourceValue> before = flow.frame(put);
        final Set<Integer> made = uses.origins(before.getStack(before.getStackSize() - 1));
        final Set<Integer> allowed = new HashSet<>(made);
        allowed.add(put);
        return !made.contains(Origins.UNKNOWN) && !uses.changes(made, allowed)
                && new FieldReaders(classes).onlyRead(set, field.get().access);
    }

    private static boolean isFinalNamed(final FieldNode f, final FieldInsnNode set) {
        return f.name.equals(set.name) && (f.access & Opcodes.ACC_FINAL) != 0;
    }

    private boolean readsAgain(final FieldInsnNode set) {
        return IntStream.range(0, flow.method().instructions.size())
                .mapToObj(flow.method().instructions::get)
                .anyMatch(in -> in.getOpcode() == Opcodes.GETSTATIC && ((FieldInsnNode) in).name.equals(set.name)
                        && ((FieldInsnNode) in).owner.equals(set.owner));
    }
}
