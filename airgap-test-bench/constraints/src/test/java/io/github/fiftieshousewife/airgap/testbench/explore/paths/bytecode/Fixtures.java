package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import java.io.IOException;
import java.io.InputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

final class Fixtures {

    private Fixtures() {
    }

    static MethodNode method(final Class<?> type, final String name) throws IOException {
        final ClassNode node = new ClassNode();
        try (InputStream in = type.getResourceAsStream(type.getSimpleName() + ".class")) {
            new ClassReader(in).accept(node, 0);
        }
        return node.methods.stream().filter(each -> each.name.equals(name)).findFirst()
                .orElseThrow(() -> new IOException(name));
    }
}
