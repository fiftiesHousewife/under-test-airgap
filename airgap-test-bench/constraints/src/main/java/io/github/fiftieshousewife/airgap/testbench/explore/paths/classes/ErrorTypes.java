package io.github.fiftieshousewife.airgap.testbench.explore.paths.classes;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

// The application's error types: the items of a list or collection an exception of the application's takes in its
// constructor, such as a validation exception made with the list of errors a validator collected, where the exception
// is a client error (see Hierarchy). Making one is an error site, wherever it is thrown
final class ErrorTypes {

    private static final Pattern ITEMS = Pattern.compile("Ljava/util/(?:List|Collection)<L([^;<>]+);>");
    private static final String THROWABLE = "java/lang/Throwable";

    private ErrorTypes() {
    }

    static Set<String> of(final Iterable<ClassNode> classes, final UnaryOperator<String> superclassOf,
            final Predicate<String> isClientError) {
        final Set<String> types = new HashSet<>();
        for (final ClassNode each : classes) {
            if (isThrowable(each.name, superclassOf) && isClientError.test(each.name)) {
                each.methods.stream()
                        .filter(method -> "<init>".equals(method.name) && method.signature != null)
                        .forEach(constructor -> addItems(constructor, types));
            }
        }
        return types;
    }

    private static void addItems(final MethodNode constructor, final Set<String> types) {
        final Matcher items = ITEMS.matcher(constructor.signature);
        while (items.find()) {
            types.add(items.group(1));
        }
    }

    private static boolean isThrowable(final String type, final UnaryOperator<String> superclassOf) {
        for (String each = type; each != null; each = superclassOf.apply(each)) {
            if (THROWABLE.equals(each)) {
                return true;
            }
        }
        return false;
    }
}
