package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities.RowSaves;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

// The application's mapping read from its classes: a repository's entity and the entity's table
final class Entities {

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
        return RowSaves.entityOf(walker.get()::node, repository);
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
