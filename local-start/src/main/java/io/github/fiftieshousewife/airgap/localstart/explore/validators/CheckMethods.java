package io.github.fiftieshousewife.airgap.localstart.explore.validators;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

// The methods a validator calls, each read once from its class file: the ways it fails (see Failings); whether it is
// a setter, one taking a text and storing it with nothing compared, as a builder's parameter("name") is; and whether
// it throws when its first parameter, a condition, is false. A method not on the class path does none of these
final class CheckMethods {

    private final ClassFiles classes;
    private final Map<String, List<Failing>> failings = new HashMap<>();
    private final Map<String, Boolean> conditions = new HashMap<>();
    private final Walks checking = new Walks(this::throwsOnFalse);
    private final Walks plain = new Walks(ignored -> false);

    CheckMethods(final ClassFiles classes) {
        this.classes = classes;
    }

    Walks walks() {
        return checking;
    }

    List<Failing> of(final MethodInsnNode call) {
        return failings.computeIfAbsent(key(call), ignored -> method(call)
                .map(found -> Failings.in(new Origins(call.owner, found), found, checking))
                .orElse(Collections.emptyList()));
    }

    boolean isSetter(final MethodInsnNode call) {
        return call.desc.startsWith("(Ljava/lang/String;)L") && method(call).filter(found -> !compares(found)
                && contains(found, Opcodes.PUTFIELD)).isPresent();
    }

    private boolean throwsOnFalse(final MethodInsnNode call) {
        return call.desc.startsWith("(Z") && conditions.computeIfAbsent(key(call), ignored -> method(call)
                .filter(found -> (found.access & Opcodes.ACC_STATIC) != 0).map(this::failsOnFalse).orElse(false));
    }

    // Whether a branch on the first parameter leads to an error when it is false
    private boolean failsOnFalse(final MethodNode method) {
        for (final AbstractInsnNode each : method.instructions) {
            if (Jumps.isConditional(each) && isOnALoadedValue(each)) {
                return Jumps.failing((JumpInsnNode) each, plain).filter(failed -> failed.getError() != null
                        && failed.getOpcode() == Opcodes.IFEQ).isPresent();
            }
        }
        return false;
    }

    private static boolean isOnALoadedValue(final AbstractInsnNode jump) {
        return jump.getPrevious() != null && jump.getPrevious().getOpcode() == Opcodes.ILOAD;
    }

    private Optional<MethodNode> method(final MethodInsnNode call) {
        return classes.named(call.owner).flatMap(node -> node.methods.stream().filter(each -> each.name
                .equals(call.name) && each.desc.equals(call.desc) && each.instructions.size() > 0).findFirst());
    }

    private static boolean compares(final MethodNode method) {
        for (final AbstractInsnNode each : method.instructions) {
            if (Jumps.isConditional(each)) {
                return true;
            }
        }
        return false;
    }

    private static boolean contains(final MethodNode method, final int opcode) {
        for (final AbstractInsnNode each : method.instructions) {
            if (each.getOpcode() == opcode) {
                return true;
            }
        }
        return false;
    }

    private static String key(final MethodInsnNode call) {
        return call.owner + "." + call.name + call.desc + Type.getReturnType(call.desc).getSort();
    }
}
