package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

/** The rows a call saves: a repository interface's save of an entity, and the entity's columns. */
public final class RowSaves {

    private static final String REPOSITORY_OF = "Repository<L";
    private final Function<String, ClassNode> nodes;
    private final Map<String, Optional<EntityColumns>> columns = new HashMap<>();

    /** @param nodes each class read, by its internal name, or null for one not read */
    public RowSaves(final Function<String, ClassNode> nodes) {
        this.nodes = nodes;
    }

    /** @return the columns of the entity the call saves, or null where it saves none */
    public EntityColumns saved(final String owner, final String name) {
        if (!"save".equals(name) && !"saveAndFlush".equals(name) || !isInterface(owner)) {
            return null;
        }
        final String entity = entityOf(nodes, owner);
        return entity == null ? null : columnsOf(entity);
    }

    /** @return the entity's columns, or null where its class isn't read */
    public EntityColumns columnsOf(final String entity) {
        return columns.computeIfAbsent(entity, e -> Optional.ofNullable(EntityAnnotations.read(nodes, e)))
                .orElse(null);
    }

    /**
     * @param repository a repository, or a wrapper holding one in a field
     * @return the entity it keeps, from its type, an interface it extends or a repository it holds, or null for none
     */
    public static String entityOf(final Function<String, ClassNode> nodes, final String repository) {
        final ClassNode n = nodes.apply(repository);
        if (n == null) {
            return null;
        }
        if (n.signature != null && n.signature.contains(REPOSITORY_OF)) {
            final String after = n.signature.substring(n.signature.indexOf(REPOSITORY_OF) + REPOSITORY_OF.length());
            return after.substring(0, after.indexOf(';'));
        }
        return Stream.concat(extended(n), held(n))
                .map(r -> entityOf(nodes, r))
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

    private boolean isInterface(final String owner) {
        final ClassNode n = nodes.apply(owner);
        return n != null && (n.access & Opcodes.ACC_INTERFACE) != 0;
    }
}
