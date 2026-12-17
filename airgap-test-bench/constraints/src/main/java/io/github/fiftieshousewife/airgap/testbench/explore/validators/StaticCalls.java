package io.github.fiftieshousewife.airgap.testbench.explore.validators;

import java.util.Arrays;
import java.util.List;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.MethodInsnNode;

// The static calls that pass on the value they are given, their first argument: a conversion such as valueOf or a
// parse, a type's own factory such as an enum's fromName(text), and asList, which converts nothing
final class StaticCalls {

    private static final List<String> TEXT = Arrays.asList("java.lang.String", "java.lang.CharSequence");
    private static final List<String> PASSED_ON = Arrays.asList("valueOf", "parseInt", "parseLong", "parseDouble",
            "asList");

    private StaticCalls() {
    }

    static boolean passesOn(final MethodInsnNode call, final int arguments) {
        return arguments > 0 && (PASSED_ON.contains(call.name) || isFactory(call, arguments));
    }

    // The value given, through the call, holding the conversion's name where the call converts it, and whether it
    // converted text, as valueOf(text) does, not a number, as an enum's valueOf(code) does
    static Origin passedOn(final MethodInsnNode call, final Origin given) {
        return given.through(call.name).toBuilder()
                .conversion("asList".equals(call.name) ? null : call.name)
                .fromText(isFromText(call))
                .build();
    }

    // Whether the argument passed on is declared as text, as a String or any CharSequence
    private static boolean isFromText(final MethodInsnNode call) {
        final Type[] arguments = Type.getArgumentTypes(call.desc);
        return !"asList".equals(call.name) && arguments.length > 0 && TEXT.contains(arguments[0].getClassName());
    }

    // An application's type's own static method taking one value and giving the type, as an enum's fromName(text) is;
    // not the JDK's, such as Optional.of or LocalDate.parse
    private static boolean isFactory(final MethodInsnNode call, final int arguments) {
        return arguments == 1 && !call.owner.startsWith("java/")
                && Type.getReturnType(call.desc).getDescriptor().equals("L" + call.owner + ";");
    }
}
