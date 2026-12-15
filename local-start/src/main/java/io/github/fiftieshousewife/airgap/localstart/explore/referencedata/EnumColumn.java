package io.github.fiftieshousewife.airgap.localstart.explore.referencedata;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

// The column of an enum a lambda reads, a field read directly or through a getter, and its value in each constant:
// the argument the constant is built with that the enum's constructor puts in the field
final class EnumColumn {

    private static final String CONSTRUCTOR = "<init>";

    private EnumColumn() {
    }

    static Optional<List<String>> valuesFor(final ClassNode type, final MethodNode lambda) {
        if ((type.access & Opcodes.ACC_ENUM) == 0) {
            return Optional.empty();
        }
        return fieldRead(type, lambda).flatMap(field -> constructors(type).stream()
                .map(constructor -> argumentPutIn(type, constructor, field).flatMap(argument -> builtWith(type,
                        constructor, argument))).filter(Optional::isPresent).map(Optional::get).findFirst());
    }

    // The enum's field the lambda reads, itself or through a getter of the enum
    private static Optional<String> fieldRead(final ClassNode type, final MethodNode lambda) {
        for (final AbstractInsnNode each : lambda.instructions.toArray()) {
            if (isFieldOf(type, each)) {
                return Optional.of(((FieldInsnNode) each).name);
            }
            if (isGetterOf(type, each)) {
                return getter(type, (MethodInsnNode) each).flatMap(getter -> fieldRead(type, getter));
            }
        }
        return Optional.empty();
    }

    private static boolean isFieldOf(final ClassNode type, final AbstractInsnNode each) {
        return each.getOpcode() == Opcodes.GETFIELD && ((FieldInsnNode) each).owner.equals(type.name);
    }

    private static boolean isGetterOf(final ClassNode type, final AbstractInsnNode each) {
        return each instanceof MethodInsnNode && ((MethodInsnNode) each).owner.equals(type.name)
                && ((MethodInsnNode) each).desc.startsWith("()")
                && Type.getReturnType(((MethodInsnNode) each).desc) != Type.VOID_TYPE;
    }

    private static Optional<MethodNode> getter(final ClassNode type, final MethodInsnNode call) {
        return type.methods.stream().filter(each -> each.name.equals(call.name) && each.desc.equals(call.desc))
                .findFirst();
    }

    private static List<MethodNode> constructors(final ClassNode type) {
        final List<MethodNode> constructors = new ArrayList<>();
        type.methods.stream().filter(each -> CONSTRUCTOR.equals(each.name)).forEach(constructors::add);
        return constructors;
    }

    // The constructor's parameter, by its place from 0, it puts in the field
    private static Optional<Integer> argumentPutIn(final ClassNode type, final MethodNode constructor,
            final String field) {
        final Sources sources = new Sources(type.name, constructor);
        return Arrays.stream(constructor.instructions.toArray()).filter(each -> each.getOpcode() == Opcodes.PUTFIELD
                && ((FieldInsnNode) each).owner.equals(type.name) && ((FieldInsnNode) each).name.equals(field))
                .map(put -> sources.onStack(put, 0).map(sources::parameterOf).orElse(OptionalInt.empty()))
                .filter(OptionalInt::isPresent)
                .map(OptionalInt::getAsInt).findFirst();
    }

    // The constant each of the enum's constants passes the constructor at that place, in the order it builds them
    private static Optional<List<String>> builtWith(final ClassNode type, final MethodNode constructor,
            final int argument) {
        final Optional<MethodNode> initializer = type.methods.stream().filter(each -> "<clinit>".equals(each.name))
                .findFirst();
        return initializer.map(clinit -> ConstantsBuilt.with(new Sources(type.name, clinit), constructor, argument));
    }
}
