package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.List;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.MethodInsnNode;

// One call in a method, with the terms for its receiver and arguments
final class Invocation {

    private static final List<String> SAME_VALUE = Arrays.asList("java/lang/String.toString",
            "java/lang/Integer.intValue", "java/lang/Long.longValue",
            "java/lang/Boolean.booleanValue", "java/lang/Double.doubleValue", "java/lang/Float.floatValue",
            "java/lang/Short.shortValue", "java/lang/Byte.byteValue", "java/lang/Character.charValue");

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

    // A call that gives back the value it is called on: a box's own value taken out, or a text's toString. Number's
    // intValue on another type converts it, and toString on anything but text makes new text
    boolean isSameValue() {
        return SAME_VALUE.contains(call.owner + "." + call.name);
    }

    // The list an iterator's next item is taken from, where the call takes it, or none
    Term iterated() {
        final boolean next = "next".equals(call.name) && arguments.isEmpty();
        return next && isIterator(receiver) ? ((CallTo) receiver).getReceiver() : null;
    }

    private static boolean isIterator(final Term t) {
        return t instanceof CallTo && "iterator".equals(((CallTo) t).getName())
                && ((CallTo) t).getArguments().isEmpty();
    }

    boolean hasNoArguments() {
        return arguments.isEmpty();
    }
}
