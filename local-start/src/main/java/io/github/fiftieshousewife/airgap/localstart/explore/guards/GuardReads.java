package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

// What a check's method reads: the entity's own fields it reads, through the entity's methods it calls, kept in the
// columns their annotations name; and the constants it and the other classes it calls compare with (see Constants)
final class GuardReads {

    private final ClassFiles classFiles;
    private final Set<String> fields = new LinkedHashSet<>();
    private final Set<String> others = new LinkedHashSet<>();
    private final Constants constants = new Constants();

    GuardReads(final ClassFiles classFiles) {
        this.classFiles = classFiles;
    }

    Optional<Guard> of(final GuardSite site) {
        final MethodInsnNode call = site.getCall();
        return classFiles.named(call.owner).map(entity -> {
            walk(entity, call.name + call.desc);
            others.forEach(other -> classFiles.named(other).ifPresent(constants::addInitial));
            final Guard.GuardBuilder guard = Guard.builder().entity(entity.name.replace('/', '.'))
                    .table(Columns.table(entity)).method(call.name)
                    .descriptor(call.desc).passes(site.isPasses()).candidates(constants.found())
                    .columns(Columns.of(entity, fields));
            return guard.build();
        });
    }

    // Each method of the entity the check runs, from the one it calls
    private void walk(final ClassNode entity, final String first) {
        final Set<String> seen = new LinkedHashSet<>();
        final Deque<String> waiting = new ArrayDeque<>();
        waiting.add(first);
        while (!waiting.isEmpty()) {
            final String next = waiting.poll();
            if (seen.add(next)) {
                entity.methods.stream().filter(method -> next.equals(method.name + method.desc)).findFirst()
                        .ifPresent(method -> read(entity.name, method, waiting));
            }
        }
    }

    private void read(final String entity, final MethodNode method, final Deque<String> waiting) {
        constants.add(method);
        for (final AbstractInsnNode each : method.instructions) {
            if (each.getOpcode() == Opcodes.GETFIELD && ((FieldInsnNode) each).owner.equals(entity)) {
                fields.add(((FieldInsnNode) each).name);
            } else if (each instanceof MethodInsnNode) {
                called(entity, (MethodInsnNode) each, waiting);
            }
        }
    }

    private void called(final String entity, final MethodInsnNode call, final Deque<String> waiting) {
        if (call.owner.equals(entity)) {
            waiting.add(call.name + call.desc);
        } else if (!call.owner.startsWith("java/")) {
            others.add(call.owner);
        }
    }
}
