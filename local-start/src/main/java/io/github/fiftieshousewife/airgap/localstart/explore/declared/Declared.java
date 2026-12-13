package io.github.fiftieshousewife.airgap.localstart.explore.declared;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.Value;

/**
 * What the constraints on a property hold: whether it must be sent, its limits in the API document's words, and the
 * values it may take, if they are a closed set.
 */
@Value
public class Declared {

    boolean required;
    Map<String, String> limits;
    List<String> allowed;

    /** @return a property no constraint is declared on */
    public static Declared none() {
        return new Declared(false, Collections.emptyMap(), Collections.emptyList());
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

    /**
     * @param other what another constraint on the same property holds
     * @return both: required if either is, the other's limits over this one's, and the first closed set
     */
    public Declared and(final Declared other) {
        final Map<String, String> both = new HashMap<>(limits);
        both.putAll(other.limits);
        return new Declared(required || other.required, both, allowed.isEmpty() ? other.allowed : allowed);
    }

    boolean isEmpty() {
        return !required && limits.isEmpty() && allowed.isEmpty();
    }
}
