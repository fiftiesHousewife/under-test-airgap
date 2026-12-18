package io.github.fiftieshousewife.airgap.testbench.explore.entities;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.Columns;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * The tables the code of the methods a request entered would save a row in, whether or not the request reached the
 * call: each call of an interface's {@code save} or {@code saveAndFlush}, as a Spring Data repository's, the row's
 * table that of the entity the repository keeps (see RepositoryTables). A request that failed before its INSERT shows
 * this way the table its create makes.
 */
public final class SavedTables {

    private static final Set<String> SAVES = new LinkedHashSet<>(Arrays.asList("save", "saveAndFlush"));

    private final ClassFiles classes;
    private final RepositoryTables repositories;
    private final Map<String, Set<String>> byMethod = new HashMap<>();

    /** @param classes the application's class files */
    public SavedTables(final ClassFiles classes) {
        this.classes = classes;
        this.repositories = new RepositoryTables(classes);
    }

    /**
     * @param entered the methods a request entered, each as {@code class.method(descriptor)}, as the agent keeps them
     * @return the tables, by their names in lower case, that those methods' code saves a row in
     */
    public Set<String> of(final Collection<String> entered) {
        return entered.stream()
                .flatMap(method -> byMethod.computeIfAbsent(method, this::savedBy).stream())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Set<String> savedBy(final String entered) {
        return classes.entered(entered)
                .map(Map.Entry::getValue)
                .map(this::savedIn)
                .orElseGet(LinkedHashSet::new);
    }

    private Set<String> savedIn(final MethodNode method) {
        return StreamSupport.stream(method.instructions.spliterator(), false)
                .filter(MethodInsnNode.class::isInstance)
                .map(MethodInsnNode.class::cast)
                .filter(call -> call.getOpcode() == Opcodes.INVOKEINTERFACE && SAVES.contains(call.name))
                .map(call -> tableOf(call.owner))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Optional<String> tableOf(final String repository) {
        return repositories.entity(repository, ignored -> true)
                .map(Columns::table)
                .map(name -> name.toLowerCase(Locale.ROOT));
    }
}
