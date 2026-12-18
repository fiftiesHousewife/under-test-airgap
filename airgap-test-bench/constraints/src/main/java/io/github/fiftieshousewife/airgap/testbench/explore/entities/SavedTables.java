package io.github.fiftieshousewife.airgap.testbench.explore.entities;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * The tables the code of the methods a request entered would save a row in, whether or not the request reached the
 * call: each call of an interface's {@code save} or {@code saveAndFlush}, as a Spring Data repository's, the row's
 * table the {@code @Table} of the first type argument the interface, or one it extends, declares that has one, such
 * as {@code Loan} of {@code JpaRepository<Loan, Long>}. A request that failed before its INSERT shows this way the
 * table its create makes.
 */
public final class SavedTables {

    private static final Set<String> SAVES = new LinkedHashSet<>(Arrays.asList("save", "saveAndFlush"));
    private static final Pattern TYPE_ARGUMENT = Pattern.compile("(?<=[<;])L([\\w/$]+)(?=[;<])");
    private static final int MOST_DEPTH = 3;

    private final ClassFiles classes;
    private final Map<String, Set<String>> byMethod = new HashMap<>();

    /** @param classes the application's class files */
    public SavedTables(final ClassFiles classes) {
        this.classes = classes;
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
                .map(call -> tableOf(call.owner, MOST_DEPTH))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    // The table of the first type argument with one that the interface declares, or an interface it extends
    private Optional<String> tableOf(final String repository, final int depth) {
        final Optional<ClassNode> type = classes.named(repository);
        final Matcher arguments = TYPE_ARGUMENT.matcher(type.map(each -> String.valueOf(each.signature)).orElse(""));
        while (arguments.find()) {
            final Optional<String> table = tableOf(arguments.group(1));
            if (table.isPresent()) {
                return table;
            }
        }
        return depth == 0 ? Optional.empty() : type.flatMap(each -> extended(each.interfaces, depth - 1));
    }

    private Optional<String> extended(final List<String> interfaces, final int depth) {
        return interfaces.stream()
                .map(each -> tableOf(each, depth))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .findFirst();
    }

    private Optional<String> tableOf(final String entity) {
        return classes.named(entity)
                .flatMap(type -> Annotated.find(type.visibleAnnotations, "Table"))
                .flatMap(table -> Annotated.value(table, "name"))
                .map(name -> String.valueOf(name).toLowerCase(Locale.ROOT));
    }
}
