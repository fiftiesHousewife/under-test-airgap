package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import java.io.IOException;
import java.io.InputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

final class FixtureMethods {

    static final String FIXTURE = "io/github/fiftieshousewife/airgap/testbench/explore/discovery/fixture/";

    private FixtureMethods() {
    }

    static MethodNode method(final String type, final String name) throws IOException {
        try (InputStream in = FixtureMethods.class.getClassLoader()
                .getResourceAsStream(FIXTURE + type + ".class")) {
            final ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            return node.methods.stream().filter(method -> method.name.equals(name)).findFirst()
                    .orElseThrow(() -> new IOException(name));
        }
    }
}
