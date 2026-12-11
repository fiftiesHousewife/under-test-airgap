package io.github.fiftieshousewife.airgap.localstart.explore.struck;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Which fields an error's wording names that a try is to blame for: the one the try changed, or one named after
 * tries that changed two different fields. A try sends several fields, and a field the wording names may hold a value
 * that is fine, as when its row's kind is named for another field's fault.
 */
public final class Blame {

    private final Map<String, Set<String>> namedWhen = new HashMap<>();

    /**
     * @param route the route tried, by its key
     * @param named the fields the wording names
     * @param changed the field the try changed; none in a first try or a binary chop's, which blames every field
     * @return the named fields the try is to blame for, taken out of {@code named}
     */
    public Set<String> blamed(final String route, final Set<String> named, final String changed) {
        if (changed != null) {
            named.removeIf(name -> !name.equals(changed) && namedBeside(route, name, changed) < 2);
        }
        return named;
    }

    private int namedBeside(final String route, final String name, final String changed) {
        final Set<String> beside = namedWhen.computeIfAbsent(String.format(Locale.ROOT, "%s %s", route,
                name.toLowerCase(Locale.ROOT)), ignoredEach -> new HashSet<>());
        beside.add(changed);
        return beside.size();
    }
}
