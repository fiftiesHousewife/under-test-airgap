package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.objectweb.asm.tree.ClassNode;

// The application's class files, each read once, by its path or its internal name
final class ClassFiles {

    private final Function<String, Optional<byte[]>> bytes;
    private final Map<String, Optional<ClassNode>> read = new HashMap<>();

    ClassFiles(final Function<String, Optional<byte[]>> bytes) {
        this.bytes = bytes;
    }

    Optional<ClassNode> node(final String path) {
        return read.computeIfAbsent(path, each -> bytes.apply(each).map(GuardReader::read));
    }

    Optional<ClassNode> named(final String internalName) {
        return node(internalName + ".class");
    }
}
