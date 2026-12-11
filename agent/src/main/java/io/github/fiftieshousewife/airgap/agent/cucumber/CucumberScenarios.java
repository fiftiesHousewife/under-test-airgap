package io.github.fiftieshousewife.airgap.agent.cucumber;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.RunningTests;
import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Names a Cucumber scenario as a test: its feature file, the scenario's line and its name, as in
 * {@code features/orders.feature:12 Placing an order}, with its tags. Read by reflection, from Cucumber 5 and later's
 * {@code Pickle} ({@code getUri}, {@code getLocation().getLine()}, {@code getName}, {@code getTags}) or Cucumber 4's
 * {@code PickleEvent} (its {@code uri} and {@code pickle} fields), so no Cucumber class is needed to compile. A feature
 * on the class path loses its {@code classpath:} prefix; one in the folder the JVM started in is named from there.
 * Loaded by the bootstrap class loader, like the gates.
 */
@SuppressWarnings("PMD.AvoidCatchingGenericException") // Cucumber's code, by reflection, may throw anything
public final class CucumberScenarios {

    private static final String UNKNOWN = "(a Cucumber scenario)";

    private CucumberScenarios() {
    }

    /** @param scenario the scenario Cucumber is about to run: a {@code Pickle} or a {@code PickleEvent} */
    public static void enter(final Object scenario) {
        RunningTests.enterScenario(name(scenario), tags(scenario));
    }

    /** The scenario has finished. */
    public static void leave() {
        RunningTests.leave();
    }

    /**
     * @param scenario a {@code Pickle} or a {@code PickleEvent}
     * @return the scenario as {@code file:line name}, or as much of that as can be read
     */
    public static String name(final Object scenario) {
        try {
            final Object uri = has(scenario, "getUri") ? call(scenario, "getUri") : field(scenario, "uri");
            final Object pickle = has(scenario, "getName") ? scenario : field(scenario, "pickle");
            return file(String.valueOf(uri)) + ":" + line(pickle) + " " + call(pickle, "getName");
        } catch (ReflectiveOperationException | RuntimeException unreadable) {
            return UNKNOWN;
        }
    }

    /**
     * @param scenario a {@code Pickle} or a {@code PickleEvent}
     * @return its tags, the feature's among them, without their {@code @}, as the JUnit Platform names them, or none
     */
    public static List<String> tags(final Object scenario) {
        try {
            final Object pickle = has(scenario, "getName") ? scenario : field(scenario, "pickle");
            final List<String> tags = new ArrayList<>();
            for (final Object tag : (Iterable<?>) call(pickle, "getTags")) {
                tags.add(withoutAt(tag instanceof String ? (String) tag : String.valueOf(call(tag, "getName"))));
            }
            return tags;
        } catch (ReflectiveOperationException | RuntimeException unreadable) {
            return Collections.emptyList();
        }
    }

    // As the JUnit Platform names Cucumber's tags: smoke, not @smoke.
    private static String withoutAt(final String tag) {
        return tag.startsWith("@") ? tag.substring(1) : tag;
    }

    // Cucumber 5 and later: getLocation().getLine(); Cucumber 4: getLocations(), the first of them.
    private static Object line(final Object pickle) throws ReflectiveOperationException {
        if (has(pickle, "getLocation")) {
            return call(call(pickle, "getLocation"), "getLine");
        }
        return call(((List<?>) call(pickle, "getLocations")).get(0), "getLine");
    }

    static String file(final String uri) {
        final String classpath = "classpath:";
        if (uri.startsWith(classpath)) {
            return uri.substring(classpath.length());
        }
        final String path = uri.startsWith("file:") ? filePath(uri) : uri;
        final String here = System.getProperty("user.dir", "") + File.separator;
        return path.startsWith(here) ? path.substring(here.length()) : path;
    }

    // Cucumber 4 writes a feature's path relative to where the JVM started, file:src/...; later, file:/home/....
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Only named in the report, never opened")
    private static String filePath(final String uri) {
        final String rest = uri.substring("file:".length());
        return rest.startsWith("/") ? new File(URI.create(uri)).getPath() : rest;
    }

    private static boolean has(final Object target, final String method) {
        return publicMethod(target.getClass(), method) != null;
    }

    private static Object call(final Object target, final String name) throws ReflectiveOperationException {
        final Method method = publicMethod(target.getClass(), name);
        if (method == null) {
            throw new NoSuchMethodException(name);
        }
        try {
            return method.invoke(target);
        } catch (InvocationTargetException failed) {
            throw new ReflectiveOperationException(failed.getCause());
        }
    }

    // The method as a public type declares it: Cucumber's classes are often not public; interfaces such as Pickle are.
    private static Method publicMethod(final Class<?> type, final String name) {
        if (type == null) {
            return null;
        }
        if (Modifier.isPublic(type.getModifiers())) {
            return declared(type, name);
        }
        final Method fromInterface = fromInterfaces(type, name);
        return fromInterface == null ? publicMethod(type.getSuperclass(), name) : fromInterface;
    }

    private static Method fromInterfaces(final Class<?> type, final String name) {
        for (final Class<?> each : type.getInterfaces()) {
            final Method method = publicMethod(each, name);
            if (method != null) {
                return method;
            }
        }
        return null;
    }

    private static Method declared(final Class<?> type, final String name) {
        try {
            return type.getMethod(name);
        } catch (NoSuchMethodException none) {
            return null;
        }
    }

    private static Object field(final Object target, final String name) throws ReflectiveOperationException {
        return target.getClass().getField(name).get(target);
    }
}
