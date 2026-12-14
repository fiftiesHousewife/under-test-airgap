package io.github.fiftieshousewife.airgap.localstart.explore.declared;

import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** What a create's body's class declares, read for each operation (see BodyConstraints). */
@FunctionalInterface
public interface Declarations {

    /**
     * @param operation a create, whose body's type and fields the document lists
     * @return each of its body's fields the body's class declares a constraint on, with what it declares
     */
    Map<String, Declared> of(Operation operation);

    /**
     * @param operation a create
     * @return each field its description names mandatory that its schema doesn't list, and that its body's class holds
     *     but nothing in the application reads; none by default
     */
    default List<String> unreadMandatory(final Operation operation) {
        return Collections.emptyList();
    }
}
