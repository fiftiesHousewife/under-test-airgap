package io.github.fiftieshousewife.airgap.localstart.explore.entities;

import java.util.Optional;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.FieldNode;

// The class a field holds, by its internal name; none for a primitive or an array
final class Types {

    private Types() {
    }

    static Optional<String> of(final FieldNode field) {
        final Type type = Type.getType(field.desc);
        return type.getSort() == Type.OBJECT ? Optional.of(type.getInternalName()) : Optional.empty();
    }
}
