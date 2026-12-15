package io.github.fiftieshousewife.airgap.localstart.explore.validators;

import io.github.fiftieshousewife.airgap.localstart.explore.declared.Declared;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

// The constraints one method of a validator puts on each field: its own checks, each named by the text the error
// rejects it by, else by the name its value was read by; and each check it calls on a builder, its bounds read from
// the call's arguments, named by the setter nearest it on the chain, such as parameter("name"), and a setter with an
// index nearer it, which names a field of the list's items, such as charges.amount. A check on a builder that runs only
// under a condition, as one on a field the code checks only once it is sent, doesn't make the field required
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
        final boolean guarded = isGuarded(call);
        final List<Failing> failings = checks.of(call).stream()
                .filter(failing -> !guarded || !Failing.REQUIRED.equals(failing.getKey())).collect(Collectors.toList());
        if (!failings.isEmpty()) {
            chainName(call).ifPresent(name -> failings.forEach(failing -> bounds.declared(failing,
                    argument(call, failing.getBound()), call)
                    .ifPresent(declared -> found.merge(name, declared, Declared::and))));
        }
    }

    // Whether the call runs only under a condition: a branch before it jumps past it, as an if block's test does when
    // the block checks a field only once it is sent
    private boolean isGuarded(final MethodInsnNode call) {
        final int at = method.instructions.indexOf(call);
        for (final AbstractInsnNode each : method.instructions) {
            if (method.instructions.indexOf(each) >= at) {
                return false;
            }
            if (Jumps.isConditional(each) && method.instructions.indexOf(((JumpInsnNode) each).label) > at) {
                return true;
            }
        }
        return false;
    }

    // The bound as the call passes it: the argument in the parameter's place, or the check's own constant
    private Origin argument(final MethodInsnNode call, final Origin bound) {
        if (bound == null || bound.getParameter() < 0) {
            return bound == null ? Origin.checked() : bound;
        }
        return origins.onStack(call, Type.getArgumentTypes(call.desc).length - 1 - bound.getParameter());
    }

    // The calls this method passes a builder to, whose own chains check the same body
    List<MethodInsnNode> passingBuilders() {
        final List<MethodInsnNode> passing = new ArrayList<>();
        for (final AbstractInsnNode each : method.instructions) {
            if (each instanceof MethodInsnNode && passesABuilder((MethodInsnNode) each)) {
                passing.add((MethodInsnNode) each);
            }
        }
        return passing;
    }

    private boolean passesABuilder(final MethodInsnNode call) {
        return !checks.isBuilder(Type.getObjectType(call.owner))
                && Arrays.stream(Type.getArgumentTypes(call.desc)).anyMatch(checks::isBuilder);
    }

    // The text the nearest setter back along the chain the call is made on was passed, after the text of a setter
    // with an index nearer it, which names a field of the list's items
    private Optional<String> chainName(final MethodInsnNode call) {
        String item = null;
        for (final MethodInsnNode each : chainBack(call)) {
            final Optional<String> named = setterText(each);
            if (named.isPresent() && !checks.isIndexed(each)) {
                return Optional.of(joined(named.get(), item));
            }
            item = item == null ? named.orElse(null) : item;
        }
        return Optional.ofNullable(item);
    }

    private List<MethodInsnNode> chainBack(final MethodInsnNode call) {
        final List<MethodInsnNode> back = new ArrayList<>();
        Optional<AbstractInsnNode> receiver = receiverOf(call);
        while (receiver.filter(MethodInsnNode.class::isInstance).isPresent() && back.size() < LONGEST_CHAIN) {
            back.add((MethodInsnNode) receiver.get());
            receiver = receiverOf((MethodInsnNode) receiver.get());
        }
        return back;
    }

    private Optional<AbstractInsnNode> receiverOf(final MethodInsnNode call) {
        return call.getOpcode() == Opcodes.INVOKESTATIC ? Optional.empty()
                : origins.source(call, Type.getArgumentTypes(call.desc).length);
    }

    private Optional<String> setterText(final MethodInsnNode call) {
        return checks.isSetter(call) ? Optional.ofNullable(origins.onStack(call,
                Type.getArgumentTypes(call.desc).length - 1).getConstant()) : Optional.empty();
    }

    private static String joined(final String outer, final String item) {
        return item == null ? outer : outer + "." + item;
    }
}
