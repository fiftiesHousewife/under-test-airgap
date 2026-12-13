package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The commands of an API document on the rows each create makes: each POST whose path is a create's path and one
 * parameter more, the row's key, with a field the document allows a few values of, each value one command, in the
 * order the document lists them.
 */
public final class RowCommands {

    private static final Pattern ON_ONE_ROW = Pattern.compile("(POST .+)/\\{([^}/]+)}");
    private final Map<String, List<RowCommand>> byCreate;

    private RowCommands(final Map<String, List<RowCommand>> byCreate) {
        this.byCreate = byCreate;
    }

    /**
     * @param operations the document's operations
     * @return the commands among them
     */
    public static RowCommands of(final List<Operation> operations) {
        final Map<String, List<RowCommand>> byCreate = new HashMap<>();
        operations.forEach(operation -> {
            final Matcher onOneRow = ON_ONE_ROW.matcher(operation.key());
            if (onOneRow.matches()) {
                commandField(operation).ifPresent(field -> operation.allowedOf(field).forEach(value -> byCreate
                        .computeIfAbsent(onOneRow.group(1), ignored -> new ArrayList<>()).add(RowCommand.builder()
                                .operation(operation).keyName(onOneRow.group(2)).field(field).value(value).build())));
            }
        });
        return new RowCommands(byCreate);
    }

    /**
     * @param create the create's route, as {@code POST /accounts}
     * @return the commands on the rows it makes
     */
    public List<RowCommand> on(final String create) {
        return byCreate.getOrDefault(create, Collections.emptyList());
    }

    private static Optional<String> commandField(final Operation operation) {
        return operation.fields().keySet().stream().filter(name -> !operation.isInPath(name)
                && !operation.allowedOf(name).isEmpty()).findFirst();
    }
}
