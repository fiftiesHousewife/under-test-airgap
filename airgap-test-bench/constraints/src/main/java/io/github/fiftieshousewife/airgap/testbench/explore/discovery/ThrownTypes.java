package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

/**
 * The exceptions a method may throw, where no failure shows which: each type it creates that can be thrown, if it
 * throws at all. Read with {@link ErrorTypes}, they give the items an exception gathers, when a try failed with no
 * exception kept.
 */
public final class ThrownTypes {

    private static final int MOST_SUPERCLASSES = 20;

    private ThrownTypes() {
    }

    /**
     * @param classes the application's class files, to follow each type's superclasses through
     * @param method a method of the application's
     * @return the internal names of the throwable types it creates, if it holds a throw; none otherwise
     */
    public static Set<String> createdWhereThrown(final ClassFiles classes, final MethodNode method) {
        if (StreamSupport.stream(method.instructions.spliterator(), false)
                .noneMatch(each -> each.getOpcode() == Opcodes.ATHROW)) {
            return Collections.emptySet();
        }
        return StreamSupport.stream(method.instructions.spliterator(), false)
                .filter(each -> each.getOpcode() == Opcodes.NEW)
                .map(each -> ((TypeInsnNode) each).desc)
                .filter(type -> isThrowable(classes, type))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    // Whether the type's superclasses reach a throwable: followed through the application's classes, and the first
    // class met that isn't among them, such as the JDK's, judged by its name
    static boolean isThrowable(final ClassFiles classes, final String type) {
        String name = type;
        for (int step = 0; name != null && step < MOST_SUPERCLASSES; step++) {
            final Optional<ClassNode> node = name.startsWith("java/") ? Optional.empty() : classes.named(name);
            if (!node.isPresent()) {
                return isThrowableByName(name);
            }
            name = node.get().superName;
        }
        return false;
    }

    private static boolean isThrowableByName(final String name) {
        return name.endsWith("Throwable") || name.endsWith("Exception") || name.endsWith("Error");
    }
}
