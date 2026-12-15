package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lists;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * A field a body sends as text that the code reads as a list, as a failed read shows (see NullKeys#readAs): sent
 * instead as a list of one item, by the item's path, such as loans[0], the field sent as text left out and forgotten.
 */
public final class ListItems {

    private static final String FIRST = "[0]";

    private ListItems() {
    }

    /**
     * @param missing the fields a try lacked, with their types
     * @param dropped what leaves a field out of the body, if the body sends it, and says whether it did
     * @param forgotten what takes a field out of the create's fields, so a failure naming the list names its item
     * @return the same, each list the body sent as text named by its first item, typed as text
     */
    public static Map<String, String> of(final Map<String, String> missing, final Predicate<String> dropped,
            final Consumer<String> forgotten) {
        final Map<String, String> named = new LinkedHashMap<>();
        missing.forEach((name, type) -> {
            if ("array".equals(type) && dropped.test(name)) {
                forgotten.accept(name);
                named.put(name + FIRST, "string");
            } else {
                named.put(name, type);
            }
        });
        return named;
    }
}
