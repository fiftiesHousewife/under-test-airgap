package io.github.fiftieshousewife.airgap.agentapi.comparisons;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * The calls that compare two values the agent's probe can copy from the stack: one object's method taking one object
 * and returning a boolean, such as equals, contains or startsWith; compareTo and compareToIgnoreCase of any two
 * values, such as two amounts or two dates; a date's comparison with another, isBefore, isAfter and isEqual of
 * java.time, and Date's before and after; Objects.equals; and Enum.valueOf, whose class is compared with by its
 * constants.
 */
public final class CompareCalls {

    private static final Set<String> STATIC = new HashSet<>(Arrays.asList("java/util/Objects.equals",
            "java/lang/Enum.valueOf"));
    private static final Set<String> TAKING_AN_OBJECT = new HashSet<>(Arrays.asList("equals", "contains",
            "containsKey"));
    private static final Set<String> TAKING_TEXT = new HashSet<>(Arrays.asList("equalsIgnoreCase", "startsWith",
            "endsWith", "matches"));
    private static final Set<String> ORDERING = new HashSet<>(Arrays.asList("compareTo", "compareToIgnoreCase"));
    private static final Set<String> DATED = new HashSet<>(Arrays.asList("isBefore", "isAfter", "isEqual", "before",
            "after"));

    private CompareCalls() {
    }

    /**
     * @param owner the class the static method is on, in its internal form
     * @param name the method's name
     * @return whether a call of it compares two values
     */
    public static boolean comparesStatic(final String owner, final String name) {
        return STATIC.contains(owner + "." + name);
    }

    /**
     * @param name the name of a method called on an object
     * @param descriptor the method's descriptor
     * @return whether a call of it compares two values
     */
    public static boolean compares(final String name, final String descriptor) {
        return takesAValue(name, descriptor) || orders(name, descriptor)
                || DATED.contains(name) && takesADate(descriptor);
    }

    private static boolean orders(final String name, final String descriptor) {
        return ORDERING.contains(name) && descriptor.startsWith("(L") && descriptor.endsWith(";)I");
    }

    private static boolean takesAValue(final String name, final String descriptor) {
        return "(Ljava/lang/Object;)Z".equals(descriptor) && TAKING_AN_OBJECT.contains(name)
                || "(Ljava/lang/String;)Z".equals(descriptor) && TAKING_TEXT.contains(name);
    }

    private static boolean takesADate(final String descriptor) {
        return descriptor.startsWith("(Ljava/time/") && descriptor.endsWith(";)Z")
                || "(Ljava/util/Date;)Z".equals(descriptor);
    }
}
