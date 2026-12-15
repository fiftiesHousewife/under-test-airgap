package io.github.fiftieshousewife.airgap.localstart.explore.referencedata;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceValue;
import org.objectweb.asm.tree.analysis.SourceInterpreter;

// Where each value in one method came from, from ASM's analysis of the instructions that made it: a parameter the
// method was passed, or a constant in its code; a method that can't be analysed has no values
final class Sources {

    private final String owner;
    private final MethodNode method;
    private final List<Frame<SourceValue>> frames;

    Sources(final String owner, final MethodNode method) {
        this.owner = owner;
        this.method = method;
        this.frames = analysed(owner, method);
    }

    String ownerName() {
        return owner;
    }

    MethodNode analysedMethod() {
        return method;
    }

    // The value the stack holds before the instruction runs, counted down from its top at 0
    Optional<SourceValue> onStack(final AbstractInsnNode at, final int below) {
        final int index = method.instructions.indexOf(at);
        final Frame<SourceValue> frame = index < frames.size() ? frames.get(index) : null;
        return frame == null || frame.getStackSize() <= below ? Optional.empty()
                : Optional.of(frame.getStack(frame.getStackSize() - 1 - below));
    }

    // The parameter's place from 0, if the value is only ever the one the method was passed there
    OptionalInt parameterOf(final SourceValue value) {
        final Optional<AbstractInsnNode> only = only(value).filter(VarInsnNode.class::isInstance);
        if (!only.isPresent()) {
            return OptionalInt.empty();
        }
        int slot = (method.access & Opcodes.ACC_STATIC) == 0 ? 1 : 0;
        final Type[] parameters = Type.getArgumentTypes(method.desc);
        for (int place = 0; place < parameters.length; place++) {
            if (slot == ((VarInsnNode) only.get()).var) {
                return OptionalInt.of(place);
            }
            slot += parameters[place].getSize();
        }
        return OptionalInt.empty();
    }

    // The constant's text, if the value is only ever one constant in the code
    static Optional<String> constantOf(final SourceValue value) {
        return only(value).flatMap(made -> made instanceof LdcInsnNode
                ? Optional.of(String.valueOf(((LdcInsnNode) made).cst)) : number(made));
    }

    private static Optional<String> number(final AbstractInsnNode made) {
        if (made.getOpcode() == Opcodes.BIPUSH || made.getOpcode() == Opcodes.SIPUSH) {
            return Optional.of(String.valueOf(((IntInsnNode) made).operand));
        }
        final boolean small = made.getOpcode() >= Opcodes.ICONST_M1 && made.getOpcode() <= Opcodes.ICONST_5;
        return small ? Optional.of(String.valueOf(made.getOpcode() - Opcodes.ICONST_0)) : Optional.empty();
    }

    private static Optional<AbstractInsnNode> only(final SourceValue value) {
        return value.insns.size() == 1 ? Optional.of(value.insns.iterator().next()) : Optional.empty();
    }

    private static List<Frame<SourceValue>> analysed(final String owner, final MethodNode method) {
        try {
            return Arrays.asList(new Analyzer<>(new SourceInterpreter()).analyze(owner, method));
        } catch (AnalyzerException unreadable) {
            return Collections.emptyList();
        }
    }
}
