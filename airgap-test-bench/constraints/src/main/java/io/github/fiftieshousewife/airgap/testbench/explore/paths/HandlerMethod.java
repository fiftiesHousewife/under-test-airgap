package io.github.fiftieshousewife.airgap.testbench.explore.paths;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import java.util.Comparator;
import java.util.Optional;
import lombok.Value;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * The method a route runs, found in the application's classes from the handler the routes file holds, {@code
 * a.b.C.name}, which holds no descriptor. Of several methods of that name the one with most parameters is taken, as
 * the one a framework binds a request's body, path and query to; ties go to the first descriptor in order, so the same
 * classes give the same method.
 */
@Value
public class HandlerMethod {

    private static final int NOT_WRITTEN = Opcodes.ACC_SYNTHETIC | Opcodes.ACC_BRIDGE;

    String owner;
    String name;
    String descriptor;

    /**
     * @param classes the application's classes
     * @param handler the handler as the routes file holds it, the class's name with dots then the method's
     * @return the method, if the class is on the class path and holds one of that name
     */
    public static Optional<HandlerMethod> of(final ClassFiles classes, final String handler) {
        final int dot = handler.lastIndexOf('.');
        if (dot < 1) {
            return Optional.empty();
        }
        final String name = handler.substring(dot + 1);
        return classes.named(handler.substring(0, dot).replace('.', '/'))
                .flatMap(found -> named(found, name));
    }

    private static Optional<HandlerMethod> named(final ClassNode type, final String name) {
        return type.methods.stream()
                .filter(method -> method.name.equals(name) && (method.access & NOT_WRITTEN) == 0)
                .min(Comparator.comparingInt(HandlerMethod::parameters)
                        .reversed()
                        .thenComparing(method -> method.desc))
                .map(method -> new HandlerMethod(type.name, method.name, method.desc));
    }

    private static int parameters(final MethodNode method) {
        return Type.getArgumentTypes(method.desc).length;
    }
}
