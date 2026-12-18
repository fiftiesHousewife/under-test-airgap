package io.github.fiftieshousewife.airgap.testbench.explore.entities;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.Columns;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.objectweb.asm.tree.ClassNode;

/**
 * The entity a repository keeps: the first type argument kept in a table, of the repository's own generic signature or
 * of an interface it extends, such as {@code Loan} of {@code JpaRepository<Loan, Long>}; or the first such that a
 * reader also asks for, as one with a key column.
 */
public final class RepositoryTables {

    private static final Pattern TYPE_ARGUMENT = Pattern.compile("(?<=[<;])L([\\w/$]+)(?=[;<])");
    private static final int MOST_DEPTH = 3;

    private final ClassFiles classes;

    /** @param classes the application's class files */
    public RepositoryTables(final ClassFiles classes) {
        this.classes = classes;
    }

    /**
     * @param repository a repository interface's internal name
     * @param kept what the entity must also be, as kept in a table with a key column; any entity for none
     * @return the class of the entity it keeps, if one of its type arguments is kept in a table and is as asked
     */
    public Optional<ClassNode> entity(final String repository, final Predicate<ClassNode> kept) {
        return entity(repository, kept, MOST_DEPTH);
    }

    private Optional<ClassNode> entity(final String repository, final Predicate<ClassNode> kept, final int depth) {
        final Optional<ClassNode> type = classes.named(repository);
        final Matcher arguments = TYPE_ARGUMENT.matcher(type.map(each -> String.valueOf(each.signature)).orElse(""));
        while (arguments.find()) {
            final Optional<ClassNode> entity = classes.named(arguments.group(1))
                    .filter(each -> Columns.table(each) != null && kept.test(each));
            if (entity.isPresent()) {
                return entity;
            }
        }
        return depth == 0 ? Optional.empty() : type.flatMap(each -> extended(each.interfaces, kept, depth - 1));
    }

    private Optional<ClassNode> extended(final List<String> interfaces, final Predicate<ClassNode> kept,
            final int depth) {
        return interfaces.stream()
                .map(each -> entity(each, kept, depth))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .findFirst();
    }
}
