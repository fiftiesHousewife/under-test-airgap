package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * The fields a try lacked, each with its type: those the code read as null at a fault's frame, those a 400 named, and
 * those the validators at the fault's frames require (see {@link CheckedRequired}); none under a value the try sent.
 * Those the code read or its validators require are required as the bytecode shows; those only a 400 named, as a
 * message does.
 */
@Builder
public final class LackedFields {

    private static final String EMPTY_OBJECT = "{}";
    private final Map<String, String> readAsNull;
    private final Map<String, String> named;
    private final Map<String, String> validated;
    private final Map<String, String> body;

    /** @return every field the try lacked, with its type, in the order read: at the frames, in the 400, validated */
    public Map<String, String> all() {
        final Map<String, String> missing = new LinkedHashMap<>(readAsNull);
        named.forEach(missing::putIfAbsent);
        validated.forEach(missing::putIfAbsent);
        missing.keySet().removeIf(name -> underSentValue(name, body));
        return missing;
    }

    /** @return those the code read as null or its validators require */
    public Set<String> byCode() {
        return all().keySet().stream()
                .filter(name -> readAsNull.containsKey(name) || validated.containsKey(name))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** @return those only a 400 named */
    public Set<String> byMessage() {
        final Set<String> byMessage = new LinkedHashSet<>(all().keySet());
        byMessage.removeAll(byCode());
        return byMessage;
    }

    // A name under a field sent a value (not an empty object, a map's key), or a list sent items of, was sent
    static boolean underSentValue(final String name, final Map<String, String> sent) {
        return sent.entrySet().stream().anyMatch(field -> name.startsWith(field.getKey() + ".")
                && !EMPTY_OBJECT.equals(field.getValue()) || field.getKey().startsWith(name + "["));
    }
}
