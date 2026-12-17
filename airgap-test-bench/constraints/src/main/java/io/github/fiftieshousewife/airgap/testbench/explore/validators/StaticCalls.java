package io.github.fiftieshousewife.airgap.testbench.explore.validators;

import java.util.Arrays;
import java.util.List;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.MethodInsnNode;

// The static calls that pass on the value they are given, its last argument: a conversion such as valueOf or a parse,
// a type's own factory such as an enum's fromName(text), and asList, which converts nothing
final class StaticCalls {

    private static final List<String> PASSED_ON = Arrays.asList("valueOf", "parseInt", "parseLong", "parseDouble",
            "asList");

    private StaticCalls() {
    }

    static boolean passesOn(final MethodInsnNode call, final int arguments) {
        return arguments > 0 && (PASSED_ON.contains(call.name) || isFactory(call, arguments));
    }

    // The value given, through the call, holding the conversion's name where the call converts it
    static Origin passedOn(final MethodInsnNode call, final Origin given) {
        return given.through(call.name).toBuilder()
                .conversion("asList".equals(call.name) ? null : call.name)
                .build();
    }

    // An application's type's own static method taking one value and giving the type, as an enum's fromName(text) is;
    // not the JDK's, such as Optional.of or LocalDate.parse
    private static boolean isFactory(final MethodInsnNode call, final int arguments) {
        return arguments == 1 && !call.owner.startsWith("java/")
                && Type.getReturnType(call.desc).getDescriptor().equals("L" + call.owner + ";");
    }
}
