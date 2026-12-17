package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import java.util.AbstractMap;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.objectweb.asm.Handle;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

// The method a call runs, or a lambda is made of, with its class's internal name: found in the class named, or the
// nearest class above it that declares it. The JDK's own classes are left out, and so is a method with no code
final class Callees {

    private static final List<String> JDK = Arrays.asList("java/", "javax/", "jdk/", "sun/", "com/sun/");
    private static final int MOST_SUPERCLASSES = 8;
    private final ClassFiles classes;

    Callees(final ClassFiles classes) {
        this.classes = classes;
    }

    Optional<Map.Entry<String, MethodNode>> of(final AbstractInsnNode at) {
        if (at instanceof MethodInsnNode) {
            final MethodInsnNode call = (MethodInsnNode) at;
            return declared(call.owner, call.name + call.desc, 0);
        }
        return CallSite.lambdaTarget(at).flatMap(this::of);
    }

    private Optional<Map.Entry<String, MethodNode>> of(final Handle target) {
        return declared(target.getOwner(), target.getName() + target.getDesc(), 0);
    }

    private static boolean isFollowed(final String owner, final int steps) {
        return owner != null && steps <= MOST_SUPERCLASSES && JDK.stream().noneMatch(owner::startsWith);
    }

    private Optional<Map.Entry<String, MethodNode>> declared(final String owner, final String signature,
            final int steps) {
        if (!isFollowed(owner, steps)) {
            return Optional.empty();
        }
        final Optional<ClassNode> found = classes.named(owner);
        final Optional<MethodNode> method = found.flatMap(node -> node.methods.stream()
                .filter(each -> signature.equals(each.name + each.desc)).findFirst());
        if (method.isPresent()) {
            return method.filter(each -> each.instructions.size() > 0)
                    .map(each -> new AbstractMap.SimpleImmutableEntry<>(owner, each));
        }
        return found.flatMap(node -> declared(node.superName, signature, steps + 1));
    }
}
