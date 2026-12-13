package io.github.fiftieshousewife.airgap.localstart.explore.validators;

import io.github.fiftieshousewife.airgap.localstart.explore.declared.Declared;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

// The constraints one method of a validator puts on each field: its own checks, each named by the text the error
// rejects it by, else by the name its value was read by; and each check it calls on a builder, its bounds read from
// the call's arguments, named by the setter nearest it on the chain, such as parameter("name")
final class ValidatorMethod {

    private static final int LONGEST_CHAIN = 30;
    private final CheckMethods checks;
    private final Origins origins;
    private final Bounds bounds;
    private final MethodNode method;

    ValidatorMethod(final CheckMethods checks, final String owner, final MethodNode method) {
        this.checks = checks;
        this.origins = new Origins(owner, method);
        this.bounds = new Bounds(origins);
        this.method = method;
    }

    Map<String, Declared> read() {
        final Map<String, Declared> found = new LinkedHashMap<>();
        Failings.in(origins, method, checks.walks()).forEach(failing -> nameOf(failing).ifPresent(name -> bounds
                .declared(failing, failing.getBound() == null ? Origin.checked() : failing.getBound(), null)
                .ifPresent(declared -> found.merge(name, declared, Declared::and))));
        for (final AbstractInsnNode each : method.instructions) {
            if (each instanceof MethodInsnNode) {
                chained((MethodInsnNode) each, found);
            }
        }
        return found;
    }

    private Optional<String> nameOf(final Failing failing) {
        if (failing.getBound() != null && failing.getBound().getParameter() >= 0) {
            return Optional.empty();
        }
        final AbstractInsnNode error = failing.getError();
        if (error instanceof MethodInsnNode && ((MethodInsnNode) error).name.startsWith("reject")) {
            final int arguments = Type.getArgumentTypes(((MethodInsnNode) error).desc).length;
            return Optional.ofNullable(origins.onStack(error, arguments - 1).getConstant());
        }
        return Optional.of(failing.getValue().getPath()).filter(path -> !path.isEmpty());
    }

    private void chained(final MethodInsnNode call, final Map<String, Declared> found) {
        final List<Failing> failings = checks.of(call);
        if (!failings.isEmpty()) {
            chainName(call).ifPresent(name -> failings.forEach(failing -> bounds.declared(failing,
                    argument(call, failing.getBound()), call)
                    .ifPresent(declared -> found.merge(name, declared, Declared::and))));
        }
    }

    // The bound as the call passes it: the argument in the parameter's place, or the check's own constant
    private Origin argument(final MethodInsnNode call, final Origin bound) {
        if (bound == null || bound.getParameter() < 0) {
            return bound == null ? Origin.checked() : bound;
        }
        return origins.onStack(call, Type.getArgumentTypes(call.desc).length - 1 - bound.getParameter());
    }

    // The text the nearest setter back along the chain the call is made on was passed
    private Optional<String> chainName(final MethodInsnNode call) {
        MethodInsnNode at = call;
        for (int steps = 0; steps < LONGEST_CHAIN; steps++) {
            final Optional<AbstractInsnNode> receiver = origins.source(at, Type.getArgumentTypes(at.desc).length);
            if (!receiver.filter(MethodInsnNode.class::isInstance).isPresent()) {
                return Optional.empty();
            }
            at = (MethodInsnNode) receiver.get();
            if (checks.isSetter(at)) {
                return Optional.ofNullable(origins.onStack(at, 0).getConstant());
            }
        }
        return Optional.empty();
    }
}
