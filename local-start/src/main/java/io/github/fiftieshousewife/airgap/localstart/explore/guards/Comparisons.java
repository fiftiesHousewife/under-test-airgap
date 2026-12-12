package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceInterpreter;
import org.objectweb.asm.tree.analysis.SourceValue;

// The checks before a failure that compare a column of an entity with a constant, with equals or ==, and pass when the
// two are equal: the column, read through the entity's getter, and the value it must hold (see ComparedValues). A
// test jumping past the failure when they are equal is such a check
final class Comparisons {

    private static final String EQUALS = "(Ljava/lang/Object;)Z";
    private final ClassFiles classFiles;

    Comparisons(final ClassFiles classFiles) {
        this.classFiles = classFiles;
    }

    List<Guard> before(final ClassNode owner, final MethodNode method, final AbstractInsnNode failure) {
        final List<Frame<SourceValue>> frames = frames(owner, method);
        final List<Guard> guards = new ArrayList<>();
        final int at = method.instructions.indexOf(failure);
        for (AbstractInsnNode test = GuardReader.previous(failure); test != null && !frames.isEmpty();
                test = GuardReader.previous(test)) {
            if (test instanceof JumpInsnNode && method.instructions.indexOf(((JumpInsnNode) test).label) > at) {
                operands(test, method, frames).flatMap(this::guard).ifPresent(guards::add);
            }
        }
        return guards;
    }

    // The two values a test that passes when they are equal compares; none for any other test
    private static Optional<List<SourceValue>> operands(final AbstractInsnNode test, final MethodNode method,
            final List<Frame<SourceValue>> frames) {
        final AbstractInsnNode compared = test.getOpcode() == Opcodes.IFNE ? GuardReader.previous(test) : test;
        if (!isEquals(compared) && test.getOpcode() != Opcodes.IF_ACMPEQ) {
            return Optional.empty();
        }
        final Frame<SourceValue> frame = frames.get(method.instructions.indexOf(compared));
        return frame == null ? Optional.empty() : Optional.of(Arrays.asList(frame.getStack(frame.getStackSize() - 2),
                frame.getStack(frame.getStackSize() - 1)));
    }

    private static boolean isEquals(final AbstractInsnNode call) {
        return call instanceof MethodInsnNode && "equals".equals(((MethodInsnNode) call).name)
                && EQUALS.equals(((MethodInsnNode) call).desc);
    }

    // The column one value is read from and the value the other loads, either way round
    private Optional<Guard> guard(final List<SourceValue> operands) {
        final Optional<Guard> one = guard(operands.get(0), operands.get(1));
        return one.isPresent() ? one : guard(operands.get(1), operands.get(0));
    }

    private Optional<Guard> guard(final SourceValue read, final SourceValue loaded) {
        if (read.insns.size() != 1 || loaded.insns.size() != 1
                || !(read.insns.iterator().next() instanceof MethodInsnNode)) {
            return Optional.empty();
        }
        final MethodInsnNode getter = (MethodInsnNode) read.insns.iterator().next();
        return classFiles.named(getter.owner).filter(entity -> Columns.table(entity) != null)
                .flatMap(entity -> field(entity, getter).flatMap(field -> new ComparedValues(classFiles)
                        .of(loaded.insns.iterator().next(), field).map(value -> Guard.builder()
                                .entity(entity.name.replace('/', '.')).table(Columns.table(entity))
                                .method(getter.name).descriptor(getter.desc).passes(true)
                                .columns(Columns.of(entity, Collections.singleton(field.name))).passing(value)
                                .build())));
    }

    // The entity's own field its getter returns
    private static Optional<FieldNode> field(final ClassNode entity, final MethodInsnNode getter) {
        return entity.methods.stream().filter(method -> method.name.equals(getter.name)
                && method.desc.equals(getter.desc)).findFirst().flatMap(method -> Arrays.stream(
                        method.instructions.toArray()).filter(each -> each.getOpcode() == Opcodes.GETFIELD
                        && ((FieldInsnNode) each).owner.equals(entity.name)).findFirst())
                .flatMap(read -> entity.fields.stream().filter(each -> each.name
                        .equals(((FieldInsnNode) read).name)).findFirst());
    }

    private static List<Frame<SourceValue>> frames(final ClassNode owner, final MethodNode method) {
        try {
            return Arrays.asList(new Analyzer<>(new SourceInterpreter()).analyze(owner.name, method));
        } catch (AnalyzerException unreadable) {
            return Collections.emptyList();
        }
    }
}
