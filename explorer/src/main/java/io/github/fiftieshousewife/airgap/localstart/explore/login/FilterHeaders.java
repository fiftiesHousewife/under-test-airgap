package io.github.fiftieshousewife.airgap.localstart.explore.login;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import java.io.File;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

/**
 * The headers an application's request filters read by a constant name, as a two-factor filter reads the header its
 * access token is sent in, read from the class files of the application's package without loading them. A filter is
 * a class that is, or extends, a servlet filter, Spring's filters or the JDK HTTP server's.
 */
public final class FilterHeaders {

    private static final List<String> FILTERS = Arrays.asList("javax/servlet/Filter", "jakarta/servlet/Filter",
            "org/springframework/web/filter/OncePerRequestFilter", "org/springframework/web/filter/GenericFilterBean",
            "com/sun/net/httpserver/Filter");
    private static final int SUPERCLASSES = 5;
    private static final int PACKAGE_PARTS = 3;
    private final ClassPathFiles files;
    private final ClassFiles classes;

    /** @param classPath the application's class path */
    public FilterHeaders(final List<File> classPath) {
        this.files = new ClassPathFiles(classPath);
        this.classes = new ClassFiles(files);
    }

    /**
     * @param mainClass the application's main class, whose first three package parts are read
     * @return the headers its filters read, in the order the classes are read
     */
    public Set<String> of(final String mainClass) {
        final Set<String> headers = new LinkedHashSet<>();
        if (mainClass != null) {
            files.classesUnder(place(mainClass)).forEach(path -> classes.node(path).filter(this::isFilter)
                    .ifPresent(node -> headers.addAll(readIn(node))));
        }
        return headers;
    }

    static String place(final String mainClass) {
        final String[] parts = mainClass.split("\\.");
        return String.join("/", Arrays.copyOf(parts, Math.min(PACKAGE_PARTS, Math.max(1, parts.length - 1))));
    }

    private boolean isFilter(final ClassNode node) {
        Optional<ClassNode> type = Optional.of(node);
        for (int depth = 0; depth < SUPERCLASSES && type.isPresent(); depth++) {
            if (declaresFilter(type.get())) {
                return true;
            }
            type = Optional.ofNullable(type.get().superName).flatMap(classes::named);
        }
        return false;
    }

    private static boolean declaresFilter(final ClassNode node) {
        return FILTERS.contains(node.superName) || node.interfaces.stream().anyMatch(FILTERS::contains);
    }

    // Each constant text passed straight to a call reading a header, as request.getHeader("X-Token") is
    static Collection<String> readIn(final ClassNode node) {
        final Set<String> read = new LinkedHashSet<>();
        node.methods.forEach(method -> StreamSupport.stream(method.instructions.spliterator(), false)
                .flatMap(FilterHeaders::headerRead).forEach(read::add));
        return read;
    }

    private static Stream<String> headerRead(final AbstractInsnNode made) {
        final AbstractInsnNode next = made.getNext();
        return made instanceof LdcInsnNode && ((LdcInsnNode) made).cst instanceof String
                && next instanceof MethodInsnNode && readsHeader((MethodInsnNode) next)
                ? Stream.of((String) ((LdcInsnNode) made).cst) : Stream.empty();
    }

    private static boolean readsHeader(final MethodInsnNode call) {
        return call.name.startsWith("get") && (call.name + call.owner).toLowerCase(Locale.ROOT).contains("header");
    }
}
