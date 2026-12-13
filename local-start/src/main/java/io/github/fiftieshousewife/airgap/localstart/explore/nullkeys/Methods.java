package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import java.util.Optional;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

// The method a frame was in, among those of its name, as the one holding the frame's line; none where the class isn't
// on the application's class path, as the JDK's and a framework's classes aren't
final class Methods {

    private Methods() {
    }

    static Optional<ValueSources> at(final ClassFiles classFiles, final ThrownAt frame) {
        return classFiles.named(frame.getClassName().replace('.', '/')).flatMap(node -> node.methods.stream()
                .filter(method -> method.name.equals(frame.getMethod()) && holds(method, frame.getLine()))
                .findFirst().map(method -> new ValueSources(owner(node), method, new Called(classFiles, 0))));
    }

    private static boolean holds(final MethodNode method, final int line) {
        return !Instructions.onLine(method, line).isEmpty();
    }

    private static String owner(final ClassNode node) {
        return node.name;
    }
}
