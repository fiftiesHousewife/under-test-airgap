package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import java.util.Optional;
import java.util.function.Function;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

/**
 * Reads, from the application's class files without loading them, the check an exception was thrown on: in the
 * method that threw it, the call returning true or false whose test jumps over making the exception, as
 * {@code if (client.isNotActive()) throw new ClientNotActiveException(id);} compiles. Only that shape is read: a check
 * of several conditions, or on a value not returned by a call, reads nothing.
 */
public final class GuardReader {

    private final ClassFiles classFiles;

    public GuardReader(final Function<String, Optional<byte[]>> classFiles) {
        this.classFiles = new ClassFiles(classFiles);
    }

    /**
     * @param thrownAt the frame the exception was thrown at
     * @param exception the exception's binary name
     * @return the check, if the method that threw it holds one of the shape read
     */
    public Optional<Guard> of(final ThrownAt thrownAt, final String exception) {
        return classFiles.node(thrownAt.path()).flatMap(node -> method(node, thrownAt.getMethod()))
                .flatMap(method -> site(method, exception.replace('.', '/')))
                .flatMap(site -> new GuardReads(classFiles).of(site));
    }

    private static Optional<MethodNode> method(final ClassNode node, final String name) {
        return node.methods.stream().filter(method -> method.name.equals(name)).findFirst();
    }

    private static Optional<GuardSite> site(final MethodNode method, final String exception) {
        for (final AbstractInsnNode each : method.instructions) {
            if (each.getOpcode() == Opcodes.NEW && ((TypeInsnNode) each).desc.equals(exception)) {
                return siteBefore(each);
            }
        }
        return Optional.empty();
    }

    // The test and call just before making the exception: a call to a method taking nothing and returning a boolean
    private static Optional<GuardSite> siteBefore(final AbstractInsnNode made) {
        final AbstractInsnNode test = previous(made);
        final AbstractInsnNode call = test == null ? null : previous(test);
        if (!isTest(test) || !(call instanceof MethodInsnNode) || !"()Z".equals(((MethodInsnNode) call).desc)) {
            return Optional.empty();
        }
        // IFEQ jumps over the throw when the call returns false, so false passes; IFNE the other way round
        return Optional.of(new GuardSite((MethodInsnNode) call, test.getOpcode() == Opcodes.IFNE));
    }

    private static boolean isTest(final AbstractInsnNode test) {
        return test != null && (test.getOpcode() == Opcodes.IFEQ || test.getOpcode() == Opcodes.IFNE);
    }

    private static AbstractInsnNode previous(final AbstractInsnNode from) {
        AbstractInsnNode at = from.getPrevious();
        while (at != null && at.getOpcode() < 0) {
            at = at.getPrevious();
        }
        return at;
    }

    static ClassNode read(final byte[] bytes) {
        final ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_FRAMES);
        return node;
    }
}
