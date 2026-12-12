package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.objectweb.asm.tree.ClassNode;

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
}
