package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

// What reflection found in the application's classes, kept from one solve to the next: the classes do not change
public final class Reflections {

    final Map<Class<?>, Method[]> publicMethods = new HashMap<>();
    final Map<Class<?>, Method[]> declared = new HashMap<>();
    final Map<String, Object> staticSets = new HashMap<>();
}
