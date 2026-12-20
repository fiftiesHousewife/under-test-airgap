package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.io.Reader;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.ProtectionDomain;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Hooks each handler named in its settings, so that a request carrying the solve marker in its body runs the
 * solver inside that request, with the application's real objects, and responds with the solved body.
 */
public final class SolveAgent {

    static final Properties SETTINGS = new Properties();

    private SolveAgent() {
    }

    /**
     * @param args the settings file: {@code handlers}, {@code dirs}, {@code doc} and {@code solverClasspath}
     * @param inst the JVM's instrumentation
     * @throws IOException if the settings can't be read
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "The agent reads the files its own argument names")
    public static void premain(final String args, final Instrumentation inst) throws IOException {
        if (args == null || !Files.exists(Paths.get(args))) {
            return;
        }
        load(Paths.get(args));
        final List<String[]> handlers = handlers();
        inst.addTransformer(new ClassFileTransformer() {
            @Override
            public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                    final ProtectionDomain domain, final byte[] bytes) {
                final List<String[]> here = handlers.stream()
                        .filter(h -> h[0].equals(className))
                        .collect(Collectors.toList());
                return here.isEmpty() ? null : hook(bytes, here);
            }
        });
    }

    private static void load(final Path settings) throws IOException {
        try (Reader r = Files.newBufferedReader(settings, StandardCharsets.UTF_8)) {
            SETTINGS.load(r);
        }
        SETTINGS.setProperty("dirsText", new String(Files.readAllBytes(Paths.get(SETTINGS.getProperty("dirs"))),
                StandardCharsets.UTF_8));
    }

    // Each handler named in the settings, as its class, method and descriptor
    private static List<String[]> handlers() {
        return Arrays.stream(SETTINGS.getProperty("handlers").split(","))
                .map(String::trim)
                .filter(h -> !h.isEmpty())
                .map(h -> h.split("\\s+"))
                .collect(Collectors.toList());
    }

    static byte[] hook(final byte[] bytes, final List<String[]> handlers) {
        final ClassReader reader = new ClassReader(bytes);
        final ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        reader.accept(new Hooking(writer, handlers), 0);
        return writer.toByteArray();
    }

    // A class's methods, each handler among them entering the hook first
    private static final class Hooking extends ClassVisitor {
        private final List<String[]> handlers;

        Hooking(final ClassWriter writer, final List<String[]> handlers) {
            super(Opcodes.ASM9, writer);
            this.handlers = handlers;
        }

        @Override
        public MethodVisitor visitMethod(final int access, final String n, final String d, final String signature,
                final String[] exceptions) {
            final MethodVisitor mv = super.visitMethod(access, n, d, signature, exceptions);
            return handlers.stream()
                    .filter(x -> x[1].equals(n) && x[2].equals(d))
                    .findFirst()
                    .<MethodVisitor>map(h -> new Entering(mv, d, String.join(" ", h)))
                    .orElse(mv);
        }
    }

    // A handler's code, with the call to the hook before it
    private static final class Entering extends MethodVisitor {
        private final String desc;
        private final String id;

        Entering(final MethodVisitor mv, final String desc, final String id) {
            super(Opcodes.ASM9, mv);
            this.desc = desc;
            this.id = id;
        }

        @Override
        public void visitCode() {
            super.visitCode();
            HookCode.enter(mv, desc, id);
        }
    }
}
