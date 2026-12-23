package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import org.objectweb.asm.Type;

// A handler's method asked to take a body
record Asked(Object handler, String name, String start) {

    MethodRef ref() {
        return new MethodRef(Type.getInternalName(handler.getClass()), name, SolveFixtures.TEXT_HANDLER);
    }
}
