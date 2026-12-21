package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Constants;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.Type;

// A method of the JDK's value classes, which reads nothing but its receiver and arguments, run on constants: each
// argument as the method's parameter types it, as the bytecode holds a boolean or a char as an int, and the result as
// the bytecode compares it
final class JdkValueCalls {

    private static final Set<String> VALUE_CLASSES = new HashSet<>(Arrays.asList("java/lang/String",
            "java/lang/Integer", "java/lang/Long", "java/lang/Boolean", "java/lang/Character", "java/lang/Math"));

    private JdkValueCalls() {
    }

    static boolean isValueClass(final String owner) {
        return VALUE_CLASSES.contains(owner);
    }

    static Object run(final CallTo c, final Object receiver, final List<Object> args) {
        try {
            final Class<?> type = Class.forName(Type.getObjectType(c.getOwner()).getClassName());
            final Method m = method(type, c);
            return fits(m, type, receiver)
                    ? compared(m.invoke(receiver, typed(m.getParameterTypes(), args)))
                    : Constants.NOT_CONSTANT;
        } catch (ReflectiveOperationException | RuntimeException failed) {
            return Constants.NOT_CONSTANT;
        }
    }

    private static boolean fits(final Method m, final Class<?> type, final Object receiver) {
        return m != null && Modifier.isStatic(m.getModifiers()) == (receiver == null)
                && (receiver == null || type.isInstance(receiver));
    }

    private static Method method(final Class<?> type, final CallTo c) {
        return Arrays.stream(type.getMethods())
                .filter(m -> m.getName().equals(c.getName()))
                .filter(m -> Type.getMethodDescriptor(m).equals(c.getDescriptor()))
                .findFirst()
                .orElse(null);
    }

    private static Object[] typed(final Class<?>[] types, final List<Object> args) {
        final Object[] out = new Object[args.size()];
        for (int k = 0; k < out.length; k++) {
            out[k] = typed(types[k], args.get(k));
        }
        return out;
    }

    private static Object typed(final Class<?> type, final Object arg) {
        if (!(arg instanceof Number)) {
            return arg;
        }
        final Number n = (Number) arg;
        if (type == boolean.class) {
            return n.intValue() != 0;
        }
        return type == char.class ? (char) n.intValue() : arg;
    }

    private static Object compared(final Object result) {
        if (result instanceof Boolean) {
            return (Boolean) result ? 1 : 0;
        }
        return result instanceof Character ? (int) (Character) result : result;
    }
}
