package io.github.fiftieshousewife.airgap.agent.spring;

import java.lang.reflect.Method;
import java.util.regex.Pattern;

/**
 * Which property of a Spring environment holds an address, and, where Spring Boot knows it, where that property was
 * read: {@code class path resource [application.properties] - 3:21}. The property sources are searched in Spring's
 * own order, so the one found is the one Spring uses.
 */
public final class SpringSettings {

    private static final String ORIGIN_LOOKUP = "org.springframework.boot.origin.OriginLookup";

    private SpringSettings() {
    }

    /**
     * @param environment a Spring {@code ConfigurableEnvironment}
     * @param address the host, or other text, a call tried to reach
     * @param port the call's port, or a negative number for none
     * @return the property's name and where it was read (or {@code null} if Spring Boot doesn't know), or an
     *     empty array if no property holds it
     */
    public static String[] holding(final Object environment, final String address, final int port) {
        final Object sources = SpringEnvironments.call(environment,
                "org.springframework.core.env.ConfigurableEnvironment", "getPropertySources");
        if (!(sources instanceof Iterable) || address.isEmpty()) {
            return new String[0];
        }
        final Pattern holds = holdingPattern(address, port);
        for (final Object source : (Iterable<?>) sources) {
            final String name = propertyHolding(source, holds);
            if (name != null) {
                return new String[] {name, originOf(source, name)};
            }
        }
        return new String[0];
    }

    private static String propertyHolding(final Object source, final Pattern holds) {
        final Object names = SpringEnvironments.call(source, "org.springframework.core.env.EnumerablePropertySource",
                "getPropertyNames");
        if (!(names instanceof String[])) {
            return null;
        }
        final Method getProperty = SpringEnvironments.methodOf(source, "org.springframework.core.env.PropertySource",
                "getProperty");
        for (final String name : (String[]) names) {
            final Object value = valueOf(source, getProperty, name);
            if (value != null && holds.matcher(String.valueOf(value)).find()) {
                return name;
            }
        }
        return null;
    }

    // A property's value, or null for one about the program itself.
    private static Object valueOf(final Object source, final Method getProperty, final String name) {
        return isAboutTheProgram(name) ? null : SpringEnvironments.invoke(source, getProperty, name);
    }

    // Environment variables the shell sets about the program running, not settings: _ holds the program's own path
    // (the java binary, which a JVM starting java would otherwise seem to have read from it).
    static boolean isAboutTheProgram(final String name) {
        return "_".equals(name) || name.startsWith("JAVA_MAIN_CLASS_");
    }

    // A value holds the address if it has it, host names compared without regard to case; with a port, followed by
    // that port or by none (a URL's default, or a port set apart), but not by another: localhost:8888 doesn't hold a
    // call to localhost:8761.
    static Pattern holdingPattern(final String address, final int port) {
        final String host = Pattern.quote(address);
        final String after = port < 0 ? "" : "(?::" + port + "(?!\\d)|(?!:\\d))";
        return Pattern.compile(host + after, Pattern.CASE_INSENSITIVE);
    }

    private static String originOf(final Object source, final String name) {
        try {
            final Method lookup = Class.forName(ORIGIN_LOOKUP, false, source.getClass().getClassLoader())
                    .getMethod("getOrigin", Object.class, Object.class);
            final Object origin = lookup.invoke(null, source, name);
            return origin == null ? null : origin.toString();
        } catch (ReflectiveOperationException | LinkageError notSpringBoot) {
            return null;
        }
    }
}
