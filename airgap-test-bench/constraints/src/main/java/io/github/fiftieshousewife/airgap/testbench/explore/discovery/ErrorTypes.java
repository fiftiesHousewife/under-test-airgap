package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.objectweb.asm.tree.ClassNode;

/**
 * The types an application gathers its errors in, read from the exception it throws with them: the item type of each
 * list, set or collection its constructors take, from their generic signatures, through its superclasses.
 */
public final class ErrorTypes {

    private static final Pattern ITEMS = Pattern.compile("Ljava/util/(?:List|Set|Collection)<L([^;<]+);>");
    private static final int MOST_SUPERCLASSES = 8;

    private ErrorTypes() {
    }

    /**
     * @param classes the application's class files
     * @param exception the exception's class, as a.b.C
     * @return the internal names of the types its constructors take a collection of
     */
    public static Set<String> of(final ClassFiles classes, final String exception) {
        final Set<String> types = new LinkedHashSet<>();
        Optional<ClassNode> type = classes.named(exception.replace('.', '/'));
        for (int step = 0; type.isPresent() && step < MOST_SUPERCLASSES; step++) {
            type.get().methods.stream().filter(method -> "<init>".equals(method.name) && method.signature != null)
                    .forEach(constructor -> itemTypes(constructor.signature, types));
            type = type.flatMap(found -> found.superName == null ? Optional.empty() : classes.named(found.superName));
        }
        return types;
    }

    private static void itemTypes(final String signature, final Set<String> types) {
        final Matcher items = ITEMS.matcher(signature);
        while (items.find()) {
            types.add(items.group(1));
        }
    }
}
