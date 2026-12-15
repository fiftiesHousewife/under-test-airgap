package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.missing;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The names the code read that a try lacked, each at the one documented field whose path ends with it where no field
 * has the name itself, as a key read from a nested object is; else as read.
 */
public final class DocumentedPaths {

    private DocumentedPaths() {
    }

    /**
     * @param missing each name read, with its type
     * @param fields the documented fields' paths
     * @return the same, each name at its documented path
     */
    public static Map<String, String> of(final Map<String, String> missing, final Collection<String> fields) {
        final Map<String, String> placed = new LinkedHashMap<>();
        missing.forEach((name, type) -> placed.putIfAbsent(pathOf(name, fields), type));
        return placed;
    }

    private static String pathOf(final String name, final Collection<String> fields) {
        if (fields.contains(name)) {
            return name;
        }
        final List<String> ending = fields.stream().filter(field -> field.endsWith("." + name))
                .collect(Collectors.toList());
        return ending.size() == 1 ? ending.get(0) : name;
    }
}
