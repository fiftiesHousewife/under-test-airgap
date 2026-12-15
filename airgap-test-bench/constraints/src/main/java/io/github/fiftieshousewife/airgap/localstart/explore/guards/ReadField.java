package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

// The entity's own field a getter returns: the first it reads, in the getter or in a method of the entity the getter
// calls, as a JPA provider that rewrites entities at build time has a getter read its field through a method it adds
final class ReadField {

    private ReadField() {
    }

    static Optional<FieldNode> of(final ClassNode entity, final MethodInsnNode getter) {
        final Set<String> seen = new HashSet<>();
        final Deque<String> waiting = new ArrayDeque<>();
        waiting.add(getter.name + getter.desc);
        while (!waiting.isEmpty()) {
            final String next = waiting.poll();
            final Optional<String> read = seen.add(next) ? method(entity, next)
                    .flatMap(method -> read(entity.name, method, waiting)) : Optional.empty();
            if (read.isPresent()) {
                return entity.fields.stream().filter(each -> each.name.equals(read.get())).findFirst();
            }
        }
        return Optional.empty();
    }

    private static Optional<MethodNode> method(final ClassNode entity, final String key) {
        return entity.methods.stream().filter(method -> key.equals(method.name + method.desc)).findFirst();
    }

    // The name of the first of the entity's fields the method reads, the entity's methods it calls left waiting
    private static Optional<String> read(final String entity, final MethodNode method, final Deque<String> waiting) {
        for (final AbstractInsnNode each : method.instructions) {
            if (each.getOpcode() == Opcodes.GETFIELD && ((FieldInsnNode) each).owner.equals(entity)) {
                return Optional.of(((FieldInsnNode) each).name);
            }
            ownCall(entity, each).ifPresent(waiting::add);
        }
        return Optional.empty();
    }

    // A call to one of the entity's own methods, by its name and descriptor
    private static Optional<String> ownCall(final String entity, final AbstractInsnNode each) {
        return each instanceof MethodInsnNode && ((MethodInsnNode) each).owner.equals(entity)
                ? Optional.of(((MethodInsnNode) each).name + ((MethodInsnNode) each).desc) : Optional.empty();
    }
}
