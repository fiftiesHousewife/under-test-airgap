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

/**
 * The commands of an API document on the rows each create makes: each POST whose path is a create's path and one
 * parameter more, the row's key, with a field the document allows a few values of, each value one command, in the
 * order the document lists them. Where the document lists none for a text in the query, the values are learned once,
 * on the first row the commands are wanted for, from the code the application runs for a value it doesn't know: the
 * command is sent {@link #UNKNOWN}, which no application's code compares with.
 */
public final class RowCommands {

    public static final String UNKNOWN = "airgapUnknownCommand";
    private static final Pattern ON_ONE_ROW = Pattern.compile("(POST .+)/\\{([^}/]+)}");
    private static final List<String> TEXT = Arrays.asList("string", "");
    private final Map<String, List<RowCommand>> byCreate = new HashMap<>();
    private final Map<String, List<RowCommand>> unlearned = new HashMap<>();
    private final BiFunction<RowCommand, String, List<String>> learned;

    private RowCommands(final BiFunction<RowCommand, String, List<String>> learned) {
        this.learned = learned;
    }

    /**
     * @param operations the document's operations
     * @return the commands among them the document lists values for
     */
    public static RowCommands of(final List<Operation> operations) {
        return of(operations, (ignoredCommand, ignoredKey) -> Collections.emptyList());
    }

    /**
     * @param operations the document's operations
     * @param learned the values a command's field takes, from the command sent with a value no code takes to the row
     *     of the key given
     * @return the commands among them
     */
    public static RowCommands of(final List<Operation> operations,
            final BiFunction<RowCommand, String, List<String>> learned) {
        final RowCommands commands = new RowCommands(learned);
        operations.forEach(commands::add);
        return commands;
    }

    /**
     * @param create the create's route, as {@code POST /accounts}
     * @param key the key of a row it made, which a command whose values aren't known yet is sent to once
     * @return the commands on the rows it makes
     */
    public List<RowCommand> on(final String create, final String key) {
        unlearned.getOrDefault(create, Collections.emptyList()).forEach(unknown -> learned.apply(unknown, key)
                .forEach(value -> byCreate.computeIfAbsent(create, ignored -> new ArrayList<>())
                        .add(unknown.toBuilder().value(value).build())));
        unlearned.remove(create);
        return byCreate.getOrDefault(create, Collections.emptyList());
    }

    /**
     * @param create the create's route
     * @return whether the rows it makes have commands, known or still to learn
     */
    public boolean has(final String create) {
        return byCreate.containsKey(create) || unlearned.containsKey(create);
    }

    private void add(final Operation operation) {
        final Matcher onOneRow = ON_ONE_ROW.matcher(operation.key());
        if (!onOneRow.matches()) {
            return;
        }
        final RowCommand.RowCommandBuilder command = RowCommand.builder().operation(operation)
                .keyName(onOneRow.group(2)).value(UNKNOWN);
        final Optional<String> listed = field(operation, name -> !operation.allowedOf(name).isEmpty());
        listed.ifPresent(field -> operation.allowedOf(field).forEach(value -> byCreate.computeIfAbsent(
                onOneRow.group(1), ignored -> new ArrayList<>()).add(command.field(field).value(value).build())));
        if (!listed.isPresent()) {
            field(operation, name -> operation.isInQuery(name) && TEXT.contains(operation.typeOf(name)))
                    .ifPresent(field -> unlearned.computeIfAbsent(onOneRow.group(1), ignored -> new ArrayList<>())
                            .add(command.field(field).build()));
        }
    }

    private static Optional<String> field(final Operation operation, final Predicate<String> chosen) {
        return operation.fields().keySet().stream().filter(name -> !operation.isInPath(name) && chosen.test(name))
                .findFirst();
    }
}
