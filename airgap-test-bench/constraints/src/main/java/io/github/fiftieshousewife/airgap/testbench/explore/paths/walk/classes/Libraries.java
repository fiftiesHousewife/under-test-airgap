package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Optional;
import java.util.function.Function;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

/**
 * Where path reading reads a class the application doesn't hold: the libraries the application runs with, as its
 * class loader finds them or as the jars it was given hold them, then the JDK's own classes. No other class the JVM
 * reading them holds is read, so what path reading finds is the same whichever JVM reads it. With none given, only
 * the application's classes and the JDK's are read.
 */
public final class Libraries {

    public static final Libraries NONE = new Libraries(ignoredName -> Optional.empty());
    private static final String JDK_HOME = new File(System.getProperty("java.home")).toURI().getPath();
    private static final int CHUNK = 8192;
    private final Function<String, Optional<byte[]>> files;

    /** @param files each class file's bytes, by its path, such as {@code com/example/Thing.class} */
    public Libraries(final Function<String, Optional<byte[]>> files) {
        this.files = files;
    }

    /** @return the libraries the class loader finds, as the application's own loader holds what it runs with */
    public static Libraries of(final ClassLoader loader) {
        return new Libraries(path -> read(loader.getResource(path)));
    }

    /** @return the class, read without its code, or none where neither the libraries nor the JDK hold it */
    public Optional<ClassNode> node(final String type) {
        final String path = type + ".class";
        final Optional<byte[]> found = files.apply(path);
        return (found.isPresent() ? found : read(jdks(ClassLoader.getSystemResource(path)))).map(Libraries::parsed);
    }

    // The JDK's own class: from its runtime image from Java 9, from its own folder before
    private static URL jdks(final URL where) {
        return where != null && ("jrt".equals(where.getProtocol()) || where.getPath().startsWith(JDK_HOME))
                ? where
                : null;
    }

    @SuppressFBWarnings(value = "URLCONNECTION_SSRF_FD",
            justification = "A class file's address from a class loader: a jar, a folder or the JDK's runtime image")
    private static Optional<byte[]> read(final URL where) {
        if (where == null) {
            return Optional.empty();
        }
        try (InputStream in = where.openStream()) {
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            final byte[] chunk = new byte[CHUNK];
            for (int n = in.read(chunk); n >= 0; n = in.read(chunk)) {
                out.write(chunk, 0, n);
            }
            return Optional.of(out.toByteArray());
        } catch (IOException unreadable) {
            return Optional.empty();
        }
    }

    private static ClassNode parsed(final byte[] bytes) {
        final ClassNode n = new ClassNode();
        new ClassReader(bytes).accept(n, ClassReader.SKIP_CODE);
        return n;
    }
}
