package io.github.fiftieshousewife.airgap.localstart.explore.declared;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import lombok.Value;

/** What a property's declared constraints hold: whether it must be sent, and its limits in the API document's words. */
@Value
public class Declared {

    boolean required;
    Map<String, String> limits;

    /** @return a property no constraint is declared on */
    public static Declared none() {
        return new Declared(false, Collections.emptyMap());
    }

    /**
     * @param others limits from another source, such as the API document
     * @return those limits with this property's own over them
     */
    public Map<String, String> over(final Map<String, String> others) {
        final Map<String, String> both = new HashMap<>(others);
        both.putAll(limits);
        return both;
    }

    Declared and(final Declared other) {
        final Map<String, String> both = new HashMap<>(limits);
        both.putAll(other.limits);
        return new Declared(required || other.required, both);
    }

    boolean isEmpty() {
        return !required && limits.isEmpty();
    }
}
