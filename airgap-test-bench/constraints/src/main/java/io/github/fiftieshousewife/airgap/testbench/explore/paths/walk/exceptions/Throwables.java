package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Map;

/** Whether a type is an exception, and whether it is unchecked, by its superclasses. */
public final class Throwables {

    private final Map<String, String> supers;

    @SuppressFBWarnings(value = "EI_EXPOSE_REP2",
            justification = "The walk's own index of superclasses, shared on purpose")
    public Throwables(final Map<String, String> supers) {
        this.supers = supers;
    }

    /** @return whether the type's first superclass in the JDK is an exception, an error or a throwable */
    public boolean isThrowable(final String type) {
        for (String t = type; t != null; t = supers.get(t)) {
            if (t.startsWith("java/")) {
                return t.endsWith("Exception") || t.endsWith("Error") || "java/lang/Throwable".equals(t);
            }
        }
        return false;
    }

    /** @return whether the type is unchecked, as far as its superclasses can be read */
    public boolean isRuntime(final String type) {
        for (String x = type; x != null; x = supers.get(x)) {
            if ("java/lang/RuntimeException".equals(x)) {
                return true;
            }
        }
        return type.startsWith("java/lang/Illegal") || type.startsWith("java/lang/NullPointer");
    }
}
