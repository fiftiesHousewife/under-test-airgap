package io.github.fiftieshousewife.airgap.testbench.explore.entities;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;

// The value a column holding an enum field needs: the first constant's name when the field's @Enumerated keeps it by
// name, else the first constant's position, as JPA keeps an enum by default
final class EnumValue {

    private static final String FIRST_POSITION = "0";

    private EnumValue() {
    }

    static Optional<String> of(final FieldNode field, final ClassFiles classes) {
        return Types.of(field)
                .flatMap(classes::named)
                .filter(type -> isEnum(type.access))
                .flatMap(enumType -> keptByName(field) ? firstConstant(enumType) : Optional.of(FIRST_POSITION));
    }

    private static boolean keptByName(final FieldNode field) {
        return Annotated.find(field.visibleAnnotations, "Enumerated")
                .flatMap(enumerated -> Annotated.value(enumerated, "value"))
                .filter("STRING"::equals)
                .isPresent();
    }

    private static Optional<String> firstConstant(final ClassNode enumType) {
        return enumType.fields.stream()
                .filter(constant -> isEnum(constant.access))
                .map(constant -> constant.name)
                .findFirst();
    }

    private static boolean isEnum(final int access) {
        return (access & Opcodes.ACC_ENUM) != 0;
    }
}
