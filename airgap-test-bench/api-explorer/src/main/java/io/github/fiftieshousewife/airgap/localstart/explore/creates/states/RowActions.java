package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The actions of an API document on the rows each create makes (see RowAction), in the order the document lists them.
 * A POST whose path is a create's path and one parameter more, the row's key, with a field the document allows a few
 * values of, has an action for each value. Where the document lists none for a text in the query, the values are
 * learned once, on the first row the actions are wanted for, from the code the application runs for a value it
 * doesn't know: the action is sent {@link #UNKNOWN}, which no application's code compares with. A POST whose path is
 * that one with a word after it, after a slash or a colon, is one action, if the document has no other operation on
 * that path or under it: one that does, as a row's list of charges, is a collection of rows of its own.
 */
public final class RowActions {

    public static final String UNKNOWN = "airgapUnknownAction";
    private static final Pattern ON_ONE_ROW = Pattern.compile("(POST .+)/\\{([^}/]+)}");
    private static final Pattern BY_PATH = Pattern.compile("(POST .+)/\\{([^}/]+)}[/:]([^/{}:]+)");
    private static final List<String> TEXT = Arrays.asList("string", "");
    private final Map<String, List<RowAction>> byCreate = new HashMap<>();
    private final Map<String, List<RowAction>> unlearned = new HashMap<>();
    private final BiFunction<RowAction, String, List<String>> learned;

    private RowActions(final BiFunction<RowAction, String, List<String>> learned) {
        this.learned = learned;
    }

    /**
     * @param operations the document's operations
     * @return the actions among them the document lists values for
     */
    public static RowActions of(final List<Operation> operations) {
        return of(operations, (ignoredAction, ignoredKey) -> Collections.emptyList());
    }

    /**
     * @param operations the document's operations
     * @param learned the values an action's field takes, from the action sent with a value no code takes to the row
     *     of the key given
     * @return the actions among them
     */
    public static RowActions of(final List<Operation> operations,
            final BiFunction<RowAction, String, List<String>> learned) {
        final RowActions actions = new RowActions(learned);
        final List<String> paths = operations.stream().map(RowActions::pathOf).collect(Collectors.toList());
        operations.forEach(operation -> actions.add(operation, paths));
        return actions;
    }

    /**
     * @param create the create's route, as {@code POST /accounts}
     * @param key the key of a row it made, which an action whose values aren't known yet is sent to once
     * @return the actions on the rows it makes
     */
    public List<RowAction> on(final String create, final String key) {
        unlearned.getOrDefault(create, Collections.emptyList()).forEach(unknown -> learned.apply(unknown, key)
                .forEach(value -> byCreate.computeIfAbsent(create, ignored -> new ArrayList<>())
                        .add(unknown.toBuilder().value(value).build())));
        unlearned.remove(create);
        return byCreate.getOrDefault(create, Collections.emptyList());
    }

    /**
     * @param create the create's route
     * @return whether the rows it makes have actions, known or still to learn
     */
    public boolean has(final String create) {
        return byCreate.containsKey(create) || unlearned.containsKey(create);
    }

    private void add(final Operation operation, final List<String> paths) {
        final Matcher byPath = BY_PATH.matcher(operation.key());
        if (byPath.matches() && isAlone(pathOf(operation), paths)) {
            byCreate.computeIfAbsent(byPath.group(1), ignored -> new ArrayList<>()).add(RowAction.builder()
                    .operation(operation).keyName(byPath.group(2)).value(byPath.group(3)).build());
        }
        final Matcher onOneRow = ON_ONE_ROW.matcher(operation.key());
        if (onOneRow.matches()) {
            addByField(operation, onOneRow);
        }
    }

    // An action's own path has no other operation on it or under it, as a list of a row's charges has its GET
    private static boolean isAlone(final String path, final List<String> paths) {
        return paths.stream().filter(each -> each.equals(path) || each.startsWith(path + "/")).count() == 1;
    }

    private static String pathOf(final Operation operation) {
        return operation.key().substring(operation.key().indexOf(' ') + 1);
    }

    private void addByField(final Operation operation, final Matcher onOneRow) {
        final RowAction.RowActionBuilder action = RowAction.builder().operation(operation)
                .keyName(onOneRow.group(2)).value(UNKNOWN);
        final Optional<String> listed = field(operation, name -> !operation.allowedOf(name).isEmpty());
        listed.ifPresent(field -> operation.allowedOf(field).forEach(value -> byCreate.computeIfAbsent(
                onOneRow.group(1), ignored -> new ArrayList<>()).add(action.field(field).value(value).build())));
        if (!listed.isPresent()) {
            field(operation, name -> operation.isInQuery(name) && TEXT.contains(operation.typeOf(name)))
                    .ifPresent(field -> unlearned.computeIfAbsent(onOneRow.group(1), ignored -> new ArrayList<>())
                            .add(action.field(field).build()));
        }
    }

    private static Optional<String> field(final Operation operation, final Predicate<String> chosen) {
        return operation.fields().keySet().stream().filter(name -> !operation.isInPath(name) && chosen.test(name))
                .findFirst();
    }
}
