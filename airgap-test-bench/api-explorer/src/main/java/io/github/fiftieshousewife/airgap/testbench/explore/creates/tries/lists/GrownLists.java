package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.lists;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * The items a create sends after the first of each list a failure said must hold a count of items (see ListCount),
 * each field as an indexed path such as allocations.order[2].allocationRule. Items differ, as an application may
 * reject two alike: a text field sends the next of the values the code takes for its name (see CodeValues), a whole
 * number counts up from 1, the first item's too, and any other field repeats the first item's value.
 */
public final class GrownLists {

    private final Set<String> fields;
    private final Function<String, String> typeOf;
    private final Map<String, List<String>> taken = new HashMap<>();
    private final Map<String, String> sentItems = new TreeMap<>();

    /**
     * @param fields the names of the create's fields
     * @param typeOf each field's type in the API document, by its name
     */
    public GrownLists(final Set<String> fields, final Function<String, String> typeOf) {
        this.fields = Collections.unmodifiableSet(fields);
        this.typeOf = typeOf;
    }

    Set<String> names() {
        return fields;
    }

    /**
     * @param path a field's whole path
     * @param values the values the model holds for it, if any, kept for the field's last name
     */
    public void take(final String path, final List<String> values) {
        if (!values.isEmpty()) {
            taken.putIfAbsent(path.substring(path.lastIndexOf('.') + 1), values);
        }
    }
    /** @return each item's field sent after a list's first item, by its indexed path */
    public Map<String, String> items() {
        return Collections.unmodifiableMap(sentItems);
    }

    /**
     * @param text the failure's text, which may say how many items a list must hold
     * @param sending the values the body sends, by field
     * @return whether the failure changed the items to send
     */
    public boolean grow(final String text, final Map<String, String> sending) {
        final Map<String, String> wanted = new TreeMap<>(sentItems);
        ListCount.of(text, fields).forEach((list, count) -> wanted.putAll(itemsOf(list, count, sending)));
        if (wanted.equals(sentItems)) {
            return false;
        }
        sentItems.putAll(wanted);
        return true;
    }

    private Map<String, String> itemsOf(final String list, final int count, final Map<String, String> sending) {
        final Map<String, String> made = new TreeMap<>();
        sending.keySet().stream().filter(field -> field.startsWith(list + ".") && fields.contains(field))
                .forEach(field -> IntStream.range(1, count).forEach(item -> valueOf(field, item, sending)
                        .ifPresent(value -> made.put(list + "[" + item + "]" + field.substring(list.length()),
                                value))));
        sending.keySet().stream().filter(field -> field.startsWith(list + ".") && isCounted(field))
                .forEach(field -> made.put(field, "1"));
        return made;
    }

    // A whole number the code takes no values for, which counts up from 1 in the first item too
    private boolean isCounted(final String field) {
        return fields.contains(field) && "integer".equals(typeOf.apply(field))
                && !taken.containsKey(field.substring(field.lastIndexOf('.') + 1));
    }

    private Optional<String> valueOf(final String field, final int item, final Map<String, String> sending) {
        final List<String> values = taken.getOrDefault(field.substring(field.lastIndexOf('.') + 1),
                Collections.emptyList());
        if (values.size() > item) {
            return Optional.of(values.get(item));
        }
        return "integer".equals(typeOf.apply(field)) ? Optional.of(String.valueOf(item + 1))
                : Optional.ofNullable(sending.get(field));
    }
}
