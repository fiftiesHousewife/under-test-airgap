package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.List;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.MethodInsnNode;

// One call in a method, with the terms for its receiver and arguments
final class Invocation {

    final MethodInsnNode call;
    final int at;
    final List<Term> arguments;
    final Term receiver;

    Invocation(final Values values, final int at, final MethodInsnNode call) {
        this.call = call;
        this.at = at;
        this.arguments = values.args(at, call.desc);
        this.receiver = call.getOpcode() == Opcodes.INVOKESTATIC ? null : values.top(at, arguments.size());
    }

    String name() {
        return call.name;
    }

    CallTo asCall() {
        return CallTo.builder()
                .owner(call.owner)
                .name(call.name)
                .descriptor(call.desc)
                .receiver(receiver)
                .arguments(arguments)
                .build();
    }

    boolean isJson() {
        return call.owner.startsWith("com/google/gson/Json")
                || call.owner.startsWith("com/fasterxml/jackson/databind/");
    }

    boolean takesOneObject() {
        final Type[] ps = Type.getArgumentTypes(call.desc);
        return ps.length == 1 && ps[0].getSort() == Type.OBJECT;
    }

    boolean hasNoArguments() {
        return arguments.isEmpty();
    }
}
