package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import io.github.fiftieshousewife.airgap.testbench.servers.SuppressForbidden;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.objectweb.asm.Type;

// A lambda the solve made, with the values it captured, passed to the application's methods as a proxy of the
// interface they take, which runs the lambda's own method
@SuppressForbidden("Runs the application's own lambda methods, which are private, as the code that made the"
        + " lambda does")
final class LambdaValue {

    private final LambdaOf lam;
    private final List<Object> captured;
    private final Reflecting r;

    LambdaValue(final Reflecting r, final LambdaOf lam, final List<Object> captured) {
        this.r = r;
        this.lam = lam;
        this.captured = captured;
    }

    Object as(final Class<?> type) {
        return Proxy.newProxyInstance(r.app, new Class<?>[] {type}, (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                return objectMethod(proxy, method, args);
            }
            if (method.isDefault()) {
                return Reflected.invokeDefault(proxy, method, args);
            }
            return run(args == null ? new ArrayList<>() : Arrays.asList(args));
        });
    }

    private Object objectMethod(final Object proxy, final Method method, final Object[] args) {
        if ("hashCode".equals(method.getName())) {
            return System.identityHashCode(proxy);
        }
        return "equals".equals(method.getName()) ? (Object) (proxy == args[0]) : "lambda " + lam.getName();
    }

    @SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_THROWABLE",
            justification = "Evaluating runs the application's own code, which may throw anything; the solve catches"
                    + " each where it judges a condition")
    private Object run(final List<Object> given) throws Throwable {
        if (captured.contains(Outcomes.UNKNOWN)) {
            throw new Undecided("a lambda's captured value");
        }
        final Method m = method();
        m.setAccessible(true);
        final List<Object> all = new ArrayList<>(captured);
        all.addAll(given);
        final Object recv = receiver(all);
        try {
            return r.timed(m, recv, r.convert(m.getParameterTypes(), all));
        } catch (InvocationTargetException t) {
            throw t.getCause();
        }
    }

    // The object a lambda of an instance method runs on, taken from the front of its arguments
    private Object receiver(final List<Object> all) {
        return lam.isStatic() ? null : Reflected.target(all.remove(0));
    }

    private Method method() throws ClassNotFoundException {
        final Class<?> owner = Class.forName(lam.getOwner().replace('/', '.'), false, r.app);
        return Arrays.stream(owner.getDeclaredMethods())
                .filter(m -> m.getName().equals(lam.getName())
                        && Type.getMethodDescriptor(m).equals(lam.getDescriptor()))
                .findFirst()
                .orElseThrow(() -> new Undecided("a lambda's method"));
    }
}
