package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.ParsedJson;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.json.JsonRoots;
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
        return read instanceof JsonRead && ((JsonRead) read).getName() instanceof Constant ? named((JsonRead) read)
                : Optional.empty();
    }

    // A read by a constant name: the body's field, where the object it reads stands for the body (see JsonRoots)
    private static Optional<FieldPath> named(final JsonRead read) {
        final String name = String.valueOf(((Constant) read.getName()).getHeld());
        return JsonRoots.isRequest(read.getObject()) ? Optional.of(new FieldPath(Collections.singletonList(name)))
                : of(read.getObject()).map(each -> each.then(name));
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
