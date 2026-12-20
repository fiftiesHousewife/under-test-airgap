package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import java.util.HashSet;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

// The text constants a request's entry method and the methods it calls, four calls deep, load: those a command
// builder sets, by which a command bus chooses its handler
final class RequestConstants {

    static final int MOST_DEPTH = 4;
    private final ClassFiles classes;
    private final Set<String> constants = new HashSet<>();
    private final Set<String> visited = new HashSet<>();

    private RequestConstants(final ClassFiles classes) {
        this.classes = classes;
    }

    static Set<String> of(final ClassFiles classes, final Called entry) {
        final RequestConstants read = new RequestConstants(classes);
        read.visit(entry, 0);
        return read.constants;
    }

    private void visit(final Called called, final int depth) {
        if (depth > MOST_DEPTH || !visited.add(called.toString())) {
            return;
        }
        classes.named(called.getOwner())
                .flatMap(node -> node.methods.stream().filter(called::isOf).findFirst())
                .ifPresent(method -> read(method, depth));
    }

    private void read(final MethodNode method, final int depth) {
        for (final AbstractInsnNode each : method.instructions) {
            if (each instanceof LdcInsnNode && ((LdcInsnNode) each).cst instanceof String) {
                constants.add((String) ((LdcInsnNode) each).cst);
            } else if (each.getOpcode() == Opcodes.GETSTATIC) {
                addFieldText((FieldInsnNode) each);
            } else {
                visitCall(each, depth);
            }
        }
    }

    private void visitCall(final AbstractInsnNode each, final int depth) {
        if (each instanceof MethodInsnNode && !"<init>".equals(((MethodInsnNode) each).name)) {
            final MethodInsnNode call = (MethodInsnNode) each;
            visit(new Called(call.owner, call.name, call.desc), depth + 1);
        }
    }

    private void addFieldText(final FieldInsnNode field) {
        classes.named(field.owner)
                .flatMap(node -> node.fields.stream().filter(each -> each.name.equals(field.name)).findFirst())
                .map((FieldNode each) -> each.value)
                .filter(String.class::isInstance)
                .ifPresent(value -> constants.add((String) value));
    }
}
