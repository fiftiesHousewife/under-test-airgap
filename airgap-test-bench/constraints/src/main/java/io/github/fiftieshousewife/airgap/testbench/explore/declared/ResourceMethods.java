package io.github.fiftieshousewife.airgap.testbench.explore.declared;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * The JAX-RS resource methods that serve an operation: each method of a class whose paths, the class's and its own,
 * end the operation's path at a slash, and whose HTTP method is the operation's; the one whose paths are longest where
 * several do, as a nested resource's paths end a longer one's too.
 */
public final class ResourceMethods {

    static final List<String> PACKAGES = Arrays.asList("Ljakarta/ws/rs/", "Ljavax/ws/rs/");
    private static final Pattern TEMPLATE = Pattern.compile("\\{[^}]*}|%7B[^%]*%7D");
    private static final Pattern SLASHES = Pattern.compile("/+");

    private ResourceMethods() {
    }

    /**
     * @param files the application's classes, every one of which is read for its annotations
     * @param classes the reader of their class files
     * @param route the operation's method and path, as {@code POST /api/v1/loans}
     * @return the resource method that serves it, as {@code a.b.C.name(Ljava/lang/String;)V}, if a class holds one
     */
    public static Optional<String> handler(final ClassPathFiles files, final ClassFiles classes, final String route) {
        final String[] parts = route.split(" ", 2);
        if (parts.length < 2) {
            return Optional.empty();
        }
        return files.classesUnder("")
                .stream()
                .map(classes::node)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .flatMap(resource -> serving(resource, parts[0], parts[1])
                        .map(m -> new SimpleImmutableEntry<>(name(resource, m), servedBy(resource, m).length())))
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey);
    }

    private static String name(final ClassNode resource, final MethodNode m) {
        return String.format(Locale.ROOT, "%s.%s%s", resource.name.replace('/', '.'), m.name, m.desc);
    }

    private static String servedBy(final ClassNode resource, final MethodNode m) {
        return joined(pathOf(resource.visibleAnnotations).orElse(""), m);
    }

    // The resource's methods that serve the HTTP method and path
    static Stream<MethodNode> serving(final ClassNode resource, final String method, final String path) {
        final String served = plain(path);
        final Optional<String> root = pathOf(resource.visibleAnnotations);
        final String verb = method.toUpperCase(Locale.ROOT) + ";";
        return root.map(at -> resource.methods
                        .stream()
                        .filter(each -> annotated(each.visibleAnnotations, verb))
                        .filter(each -> ends(served, joined(at, each))))
                .orElseGet(Stream::empty);
    }

    // Whether the paths end the path served at a slash, the paths being some
    private static boolean ends(final String served, final String paths) {
        return !paths.isEmpty() && (served.equals(paths) || served.endsWith(paths) && paths.startsWith("/"));
    }

    private static String joined(final String root, final MethodNode method) {
        return plain("/" + root + "/" + pathOf(method.visibleAnnotations).orElse(""));
    }

    private static Optional<String> pathOf(final List<AnnotationNode> annotations) {
        return annotations == null ? Optional.empty() : annotations.stream()
                .filter(each -> PACKAGES.stream().anyMatch(place -> each.desc.equals(place + "Path;")))
                .filter(each -> each.values != null && each.values.size() >= 2)
                .map(each -> String.valueOf(each.values.get(1))).findFirst();
    }

    private static boolean annotated(final List<AnnotationNode> annotations, final String name) {
        return annotations != null && annotations.stream()
                .anyMatch(each -> PACKAGES.stream().anyMatch(place -> each.desc.equals(place + name)));
    }

    // A path with each template written alike and no doubled or trailing slash
    private static String plain(final String path) {
        final String one = SLASHES.matcher(TEMPLATE.matcher(path).replaceAll("{}")).replaceAll("/");
        return one.endsWith("/") ? one.substring(0, one.length() - 1) : one;
    }
}
