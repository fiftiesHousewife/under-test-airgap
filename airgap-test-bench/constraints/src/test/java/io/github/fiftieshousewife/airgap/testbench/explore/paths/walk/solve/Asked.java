package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Comparator;
import org.objectweb.asm.Type;

// A handler's method asked to take a body
record Asked(Object handler, String name, String start) {

    MethodRef ref() {
        return new MethodRef(Type.getInternalName(handler.getClass()), name, descriptor());
    }

    // The descriptor of the handler's method of that name taking the body's text last, whatever it returns, the one of
    // fewest parameters first
    private String descriptor() {
        return Arrays.stream(handler.getClass().getMethods())
                .filter(m -> m.getName().equals(name) && takesTextLast(m))
                .sorted(Comparator.comparingInt(Method::getParameterCount))
                .map(Type::getMethodDescriptor)
                .findFirst()
                .orElse(SolveFixtures.TEXT_HANDLER);
    }

    private static boolean takesTextLast(final Method m) {
        return m.getParameterCount() > 0 && m.getParameterTypes()[m.getParameterCount() - 1] == String.class;
    }
}
