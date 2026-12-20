package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.ParsedJson;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.Value;

/** Where a field is in the body: its members' names from the top, {@code []} for an array's items. */
@Value
public class FieldPath {

    static final String ITEMS = "[]";
    List<String> steps;

    static Optional<FieldPath> of(final Expression read) {
        if (read instanceof ParsedJson) {
            return Optional.of(new FieldPath(Collections.emptyList()));
        }
        if (read instanceof JsonItem) {
            return of(((JsonItem) read).getArray()).map(array -> array.then(ITEMS));
        }
        if (read instanceof JsonRead && ((JsonRead) read).getName() instanceof Constant) {
            final String name = String.valueOf(((Constant) ((JsonRead) read).getName()).getHeld());
            return of(((JsonRead) read).getObject()).map(object -> object.then(name));
        }
        return Optional.empty();
    }

    boolean isTop() {
        return steps.isEmpty();
    }

    String last() {
        return steps.get(steps.size() - 1);
    }

    private FieldPath then(final String step) {
        final List<String> longer = new ArrayList<>(steps);
        longer.add(step);
        return new FieldPath(Collections.unmodifiableList(longer));
    }

    @Override
    public String toString() {
        return steps.stream().collect(Collectors.joining(".")).replace(".[]", "[]");
    }
}
