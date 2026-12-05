package io.github.fiftieshousewife.airgap.agent.routes;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;

// What a framework's public method with no arguments returns, read by reflection, since the agent is built without the
// framework; null where the method is missing or fails. Changes nothing.
final class Members {

    private Members() {
    }

    static Object call(final Object owner, final String name) {
        if (owner == null) {
            return null;
        }
        try {
            final Method method = owner.getClass().getMethod(name);
            return method.invoke(owner);
        } catch (ReflectiveOperationException | RuntimeException missing) {
            return null;
        }
    }

    static Collection<?> collection(final Object value) {
        return value instanceof Collection ? (Collection<?>) value : Collections.emptyList();
    }

    static Map<?, ?> map(final Object value) {
        return value instanceof Map ? (Map<?, ?>) value : Collections.emptyMap();
    }
}
