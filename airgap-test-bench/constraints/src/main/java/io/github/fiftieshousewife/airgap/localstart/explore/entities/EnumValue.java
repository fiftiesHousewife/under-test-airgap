package io.github.fiftieshousewife.airgap.localstart.explore.entities;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;

// The value a column holding an enum field needs: the first constant's name when the field is kept by name, as its
// Enumerated annotation says, or else 0, the first constant's position, as JPA keeps an enum by default
final class EnumValue {

    private EnumValue() {
    }

    static Optional<String> of(final FieldNode field, final ClassFiles classes) {
        final Optional<ClassNode> type = Types.of(field).flatMap(classes::named)
                .filter(each -> (each.access & Opcodes.ACC_ENUM) != 0);
        if (!type.isPresent()) {
            return Optional.empty();
        }
        final boolean byName = Annotated.find(field.visibleAnnotations, "Enumerated")
                .flatMap(each -> Annotated.value(each, "value")).filter("STRING"::equals).isPresent();
        return byName ? type.get().fields.stream().filter(each -> (each.access & Opcodes.ACC_ENUM) != 0)
                .map(each -> each.name).findFirst() : Optional.of("0");
    }
}
