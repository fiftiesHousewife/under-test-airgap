package io.github.fiftieshousewife.airgap.agent.start;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import net.bytebuddy.jar.asm.ClassReader;
import net.bytebuddy.jar.asm.ClassVisitor;
import net.bytebuddy.jar.asm.Opcodes;
import net.bytebuddy.jar.asm.commons.ClassRemapper;
import net.bytebuddy.jar.asm.commons.Remapper;
import org.junit.jupiter.api.Test;

// The agent's jar holds only some of the modules it is built from, so a class it refers to may be left out, and the
// agent fails only once the code that names it runs, which may be in a run no other test makes
class AgentJarTest {

    private static final String OWN = "io/github/fiftieshousewife/airgap/";

    @Test
    void holdsEveryAirgapClassItsOwnClassesReferTo() throws IOException {
        final Set<String> held = new TreeSet<>();
        final Set<String> named = new TreeSet<>();
        try (JarFile jar = new JarFile(System.getProperty("airgap.agentJar"))) {
            for (final JarEntry entry : Collections.list(jar.entries())) {
                if (entry.getName().startsWith(OWN) && entry.getName().endsWith(".class")) {
                    held.add(entry.getName().replace(".class", ""));
                    namedBy(jar, entry, named);
                }
            }
        }
        named.removeAll(held);
        assertThat(named).isEmpty();
    }

    private static void namedBy(final JarFile jar, final JarEntry entry, final Set<String> named) throws IOException {
        try (InputStream in = jar.getInputStream(entry)) {
            final ClassVisitor none = new ClassVisitor(Opcodes.ASM9) { };
            new ClassReader(in).accept(new ClassRemapper(none, new Remapper(Opcodes.ASM9) {
                @Override
                public String map(final String name) {
                    if (name.startsWith(OWN)) {
                        named.add(name);
                    }
                    return name;
                }
            }), 0);
        }
    }
}
