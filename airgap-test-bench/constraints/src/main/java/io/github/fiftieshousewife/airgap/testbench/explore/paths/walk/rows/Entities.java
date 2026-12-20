package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

// The application's mapping read from its classes: a repository's entity, from its type, an interface it extends or
// a repository it holds in a field, and the entity's table
final class Entities {

    private static final String REPOSITORY_OF = "Repository<L";
    private final Map<String, String> tables = new HashMap<>();
    private final Supplier<Walker> walker;

    Entities(final Supplier<Walker> walker) {
        this.walker = walker;
    }

    String table(final String entity) {
        return tables.computeIfAbsent(entity, e -> {
            final ClassNode n = walker.get().node(e);
            final String name = annotationValue(n == null ? null : n.visibleAnnotations,
                    "Ljakarta/persistence/Table;", "name");
            return name != null ? name.toLowerCase(Locale.ROOT) : null;
        });
    }

    String entityOf(final String repository) {
        final ClassNode n = walker.get().node(repository);
        if (n == null) {
            return null;
        }
        if (n.signature != null && n.signature.contains(REPOSITORY_OF)) {
            final String after = n.signature.substring(n.signature.indexOf(REPOSITORY_OF) + REPOSITORY_OF.length());
            return after.substring(0, after.indexOf(';'));
        }
        return Stream.concat(extended(n), held(n))
                .map(this::entityOf)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    // The interfaces a repository extends, other than Spring's own
    private static Stream<String> extended(final ClassNode n) {
        return n.interfaces == null ? Stream.empty() : n.interfaces.stream()
                .filter(i -> !i.startsWith("org/springframework"));
    }

    // The repositories a wrapper holds in its fields
    private static Stream<String> held(final ClassNode n) {
        return n.fields == null ? Stream.empty() : n.fields.stream()
                .filter(f -> f.desc.endsWith("Repository;"))
                .map(f -> f.desc.substring(1, f.desc.length() - 1));
    }

    static String annotationValue(final List<AnnotationNode> as, final String type, final String key) {
        return as == null ? null : as.stream()
                .filter(a -> a.desc.equals(type) && a.values != null)
                .map(a -> valueOf(a, key))
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    private static String valueOf(final AnnotationNode a, final String key) {
        for (int i = 0; i < a.values.size(); i += 2) {
            if (a.values.get(i).equals(key)) {
                return String.valueOf(a.values.get(i + 1));
            }
        }
        return null;
    }
}
