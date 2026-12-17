package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.Collections;
import java.util.Optional;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

final class FixtureMethods {

    static final String FIXTURE = "io/github/fiftieshousewife/airgap/testbench/explore/discovery/fixture/";
    private static final ClassPathFiles TEST_CLASSES = testClasses();

    private FixtureMethods() {
    }

    static ClassFiles classes() {
        return new ClassFiles(TEST_CLASSES);
    }

    static Optional<byte[]> classFile(final String path) {
        return TEST_CLASSES.apply(path);
    }

    static MethodNode method(final String type, final String name) throws IOException {
        final ClassNode node = new ClassNode();
        new ClassReader(classFile(FIXTURE + type + ".class").orElseThrow(() -> new IOException(type)))
                .accept(node, 0);
        return node.methods.stream().filter(method -> method.name.equals(name)).findFirst()
                .orElseThrow(() -> new IOException(name));
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The folder these tests' own classes are in")
    private static ClassPathFiles testClasses() {
        try {
            return new ClassPathFiles(Collections.singletonList(
                    new File(FixtureMethods.class.getProtectionDomain().getCodeSource().getLocation().toURI())));
        } catch (URISyntaxException unreadable) {
            throw new IllegalStateException(unreadable);
        }
    }
}
