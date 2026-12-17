package io.github.fiftieshousewife.airgap.testbench.explore.guards;

import java.util.AbstractMap;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** The application's class files, each read once, by its path or its internal name. */
public final class ClassFiles {

    private final Function<String, Optional<byte[]>> bytes;
    private final Map<String, Optional<ClassNode>> read = new HashMap<>();

    /** @param bytes each class file's bytes, by its path, such as {@link ClassPathFiles} */
    public ClassFiles(final Function<String, Optional<byte[]>> bytes) {
        this.bytes = bytes;
    }

    /**
     * @param path the class file's path in a folder or jar, such as {@code a/b/C.class}
     * @return the class, read, if it is on the class path
     */
    public Optional<ClassNode> node(final String path) {
        return read.computeIfAbsent(path, each -> bytes.apply(each).map(GuardReader::read));
    }

    /**
     * @param internalName the class's name with slashes, such as {@code a/b/C}
     * @return the class, read, if it is on the class path
     */
    public Optional<ClassNode> named(final String internalName) {
        return node(internalName + ".class");
    }

    /**
     * @param at a frame of a failure's stack
     * @return the methods of the frame's name in its class, each with the class; none if the class isn't on the
     *     class path
     */
    public List<Map.Entry<ClassNode, MethodNode>> methodsAt(final ThrownAt at) {
        return node(at.getClassName().replace('.', '/') + ".class").map(found -> found.methods.stream()
                .filter(method -> method.name.equals(at.getMethod()))
                .map(method -> (Map.Entry<ClassNode, MethodNode>) new AbstractMap.SimpleEntry<>(found, method))
                .collect(Collectors.toList())).orElse(Collections.emptyList());
    }

    /**
     * @param entered a method as the agent keeps it entered, {@code a.b.C.name(descriptor)}
     * @return the method, with its class, if the name is of that form and the class is on the class path and holds it
     */
    public Optional<Map.Entry<ClassNode, MethodNode>> entered(final String entered) {
        final int open = entered.indexOf('(');
        final int dot = open < 0 ? -1 : entered.lastIndexOf('.', open);
        if (dot <= 0) {
            return Optional.empty();
        }
        final String name = entered.substring(dot + 1, open);
        final String descriptor = entered.substring(open);
        return node(entered.substring(0, dot).replace('.', '/') + ".class").flatMap(found -> found.methods.stream()
                .filter(method -> method.name.equals(name) && method.desc.equals(descriptor)).findFirst()
                .map(method -> new AbstractMap.SimpleEntry<>(found, method)));
    }

    /**
     * @param call a call an application's method makes
     * @param text the text looked for
     * @param depth how many calls further down to look, through the application's own classes
     * @return whether the method called, or one it calls within the depth, holds the text as a constant, as a helper
     *     that reads a body's field by its name does
     */
    public boolean holdsText(final MethodInsnNode call, final String text, final int depth) {
        return depth > 0 && named(call.owner).flatMap(node -> node.methods.stream().filter(method -> method.name
                .equals(call.name) && method.desc.equals(call.desc)).findFirst())
                .filter(method -> holdsText(method.instructions, text, depth)).isPresent();
    }

    private boolean holdsText(final InsnList instructions, final String text, final int depth) {
        for (final AbstractInsnNode each : instructions) {
            if (isText(each, text) || each instanceof MethodInsnNode && holdsText((MethodInsnNode) each, text,
                    depth - 1)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isText(final AbstractInsnNode each, final String text) {
        return each instanceof LdcInsnNode && text.equals(((LdcInsnNode) each).cst);
    }
}
