package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.util.Arrays;
import org.objectweb.asm.Type;

// A handler's method asked to take a body
record Asked(Object handler, String name, String start) {

    private static final Class<?>[] TEXT = {String.class};

    MethodRef ref() {
        return new MethodRef(Type.getInternalName(handler.getClass()), name, descriptor());
    }

    // The descriptor of the handler's method of that name taking the body's text, whatever it returns
    private String descriptor() {
        return Arrays.stream(handler.getClass().getMethods())
                .filter(m -> m.getName().equals(name) && Arrays.equals(m.getParameterTypes(), TEXT))
                .map(Type::getMethodDescriptor)
                .findFirst()
                .orElse(SolveFixtures.TEXT_HANDLER);
    }
}
