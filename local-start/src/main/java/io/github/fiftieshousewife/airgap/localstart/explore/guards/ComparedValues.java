package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import java.util.List;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;

// The value a column must hold to equal a constant the code loads: a constant of an enum by its name when the field is
// kept by name, as its Enumerated annotation says, else by its position, as JPA keeps an enum by default; text or a
// number as it is
final class ComparedValues {

    private final ClassFiles classFiles;

    ComparedValues(final ClassFiles classFiles) {
        this.classFiles = classFiles;
    }

    Optional<String> of(final AbstractInsnNode loaded, final FieldNode field) {
        if (loaded instanceof FieldInsnNode && loaded.getOpcode() == Opcodes.GETSTATIC) {
            return enumConstant((FieldInsnNode) loaded, field);
        }
        return plain(loaded);
    }

    // Text or a number the code loads as it is
    private static Optional<String> plain(final AbstractInsnNode loaded) {
        if (loaded instanceof LdcInsnNode) {
            return Optional.of(String.valueOf(((LdcInsnNode) loaded).cst));
        }
        if (loaded instanceof IntInsnNode) {
            return Optional.of(String.valueOf(((IntInsnNode) loaded).operand));
        }
        final int opcode = loaded.getOpcode();
        return opcode >= Opcodes.ICONST_M1 && opcode <= Opcodes.ICONST_5
                ? Optional.of(String.valueOf(opcode - Opcodes.ICONST_0)) : Optional.empty();
    }

    private Optional<String> enumConstant(final FieldInsnNode constant, final FieldNode field) {
        return classFiles.named(constant.owner).filter(type -> (type.access & Opcodes.ACC_ENUM) != 0)
                .map(type -> byName(field) ? constant.name : String.valueOf(position(type, constant.name)));
    }

    private static int position(final ClassNode type, final String name) {
        int at = 0;
        for (final FieldNode each : type.fields) {
            if ((each.access & Opcodes.ACC_ENUM) != 0) {
                if (each.name.equals(name)) {
                    return at;
                }
                at++;
            }
        }
        return -1;
    }

    private static boolean byName(final FieldNode field) {
        return field.visibleAnnotations != null && field.visibleAnnotations.stream()
                .filter(each -> each.desc.endsWith("/persistence/Enumerated;"))
                .anyMatch(ComparedValues::keptAsText);
    }

    private static boolean keptAsText(final AnnotationNode enumerated) {
        final List<Object> values = enumerated.values;
        final Object kept = values == null || values.size() != 2 ? null : values.get(1);
        return kept instanceof String[] && "STRING".equals(((String[]) kept)[1]);
    }
}
