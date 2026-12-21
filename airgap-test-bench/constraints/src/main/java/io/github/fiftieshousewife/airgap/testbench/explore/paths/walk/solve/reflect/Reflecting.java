package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import io.github.fiftieshousewife.airgap.testbench.servers.SuppressForbidden;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.objectweb.asm.Type;

// The application's own methods, constructors and fields, run and read by reflection, each call timed
@SuppressForbidden("Runs the application's own methods, private ones included, as the code the solve follows does")
public final class Reflecting {

    public final Map<String, long[]> timings = new HashMap<>();
    public final Instances instances;
    public final BlockedWrites blockedWrites = new BlockedWrites();
    final ClassLoader app;
    private final Set<String> probedMethods = Collections.synchronizedSet(new TreeSet<>());
    private final Map<String, List<Method>> namedMethods = new HashMap<>();
    private final Reflections lasting;

    public Reflecting(final ClassLoader app, final Walker walker, final Reflections lasting) {
        this.app = app;
        this.lasting = lasting;
        this.instances = new Instances(this, walker, lasting);
    }

    // An instance method the receiver's class or a class it extends declares, found by its descriptor
    public Object own(final Object recv, final CallTo c, final List<Object> args) {
        for (Class<?> k = recv.getClass(); k != null; k = k.getSuperclass()) {
            final Optional<Method> m = declared(k, c, m2 -> !Modifier.isStatic(m2.getModifiers()));
            if (m.isPresent()) {
                probedMethods.add(k.getSimpleName() + "." + c.getName());
                return run(m.get(), recv, args);
            }
        }
        return Outcomes.UNKNOWN;
    }

    public Object invoke(final Object recv, final String name, final List<Object> args) {
        if (!isObject(recv)) {
            return Outcomes.UNKNOWN;
        }
        final List<Method> named = namedMethods.computeIfAbsent(
                recv.getClass().getName() + " " + name + " " + args.size(),
                ignoredKey -> Arrays.stream(lasting.publicMethods.computeIfAbsent(recv.getClass(), Class::getMethods))
                        .filter(m -> m.getName().equals(name) && m.getParameterCount() == args.size())
                        .collect(Collectors.toList()));
        return named.isEmpty() ? Outcomes.UNKNOWN : called(named.get(0), recv, args);
    }

    // A static method of the call's class, found by its descriptor, run with its class initialized
    public Object probe(final CallTo c, final List<Object> args) {
        try {
            final Class<?> k = Class.forName(c.getOwner().replace('/', '.'), true, app);
            final Optional<Method> m = declared(k, c,
                    m2 -> Modifier.isStatic(m2.getModifiers()) && m2.getParameterCount() == args.size());
            if (!m.isPresent()) {
                return Outcomes.UNKNOWN;
            }
            probedMethods.add(Terms.simple(c.getOwner()) + "." + c.getName());
            return run(m.get(), null, args);
        } catch (Throwable t) {
            return Outcomes.UNKNOWN;
        }
    }

    public Object timed(final Method m, final Object recv, final Object[] args) throws ReflectiveOperationException {
        final long start = System.nanoTime();
        try {
            return m.invoke(recv, args);
        } finally {
            final long[] t = timings.computeIfAbsent(m.getDeclaringClass().getSimpleName() + "." + m.getName(),
                    ignoredKey -> new long[2]);
            t[0]++;
            t[1] += System.nanoTime() - start;
        }
    }

    public Object[] convert(final Class<?>[] types, final List<Object> args) {
        return IntStream.range(0, args.size())
                .mapToObj(i -> converted(args.get(i), types[i]))
                .toArray();
    }

    private static Object converted(final Object v, final Class<?> type) {
        if (v instanceof LambdaValue && type.isInterface()) {
            return ((LambdaValue) v).as(type);
        }
        return v == null ? null : Reflected.converted(v, type);
    }

    // An object of the application's, not a body's map or list read from JSON
    private static boolean isObject(final Object recv) {
        return recv != null && !(recv instanceof Map) && !(recv instanceof List);
    }

    public Object lambda(final LambdaOf lam, final List<Object> captured) {
        return new LambdaValue(this, lam, captured);
    }

    private Optional<Method> declared(final Class<?> k, final CallTo c, final Predicate<Method> kind) {
        return Arrays.stream(lasting.declared.computeIfAbsent(k, Class::getDeclaredMethods))
                .filter(m -> m.getName().equals(c.getName())
                        && kind.test(m)
                        && Type.getMethodDescriptor(m).equals(c.getDescriptor()))
                .findFirst();
    }

    private Object run(final Method m, final Object recv, final List<Object> args) {
        try {
            m.setAccessible(true);
        } catch (RuntimeException closed) {
            return Outcomes.UNKNOWN;
        }
        return called(m, recv, args);
    }

    // A public method is run as it is, so one the application could not call stays unknown
    private Object called(final Method m, final Object recv, final List<Object> args) {
        try {
            return timed(m, recv, convert(m.getParameterTypes(), args));
        } catch (InvocationTargetException t) {
            return blockedWrites.outcome(m.getDeclaringClass().getSimpleName() + "." + m.getName(), t.getCause());
        } catch (Throwable t) {
            return Outcomes.UNKNOWN;
        }
    }

    // The methods the solve ran to learn what they do, by class and name
    public Set<String> probed() {
        return Collections.unmodifiableSet(probedMethods);
    }
}
