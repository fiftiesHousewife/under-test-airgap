package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.Value;

/**
 * Another field of the body, by its path, and the values of it under which a rule holds; with no values, the rule holds
 * whenever that field is sent.
 */
@Value
public class Condition {

    String path;
    List<String> values;

    /**
     * @param path another field's whole path
     * @return the condition that the field is sent, whatever its value
     */
    public static Condition sent(final String path) {
        return new Condition(path, Collections.emptyList());
    }

    /**
     * @param body the body being chosen, by each field's path
     * @return whether that field is sent one of the values, or sent at all where the condition holds none
     */
    public boolean isMetBy(final Map<String, String> body) {
        return values.isEmpty() ? body.get(path) != null : values.contains(body.get(path));
    }

    /** @return the condition in words, such as {@code groupId sent} or {@code rateType in [2]} */
    public String shown() {
        return values.isEmpty() ? path + " sent" : path + " in " + values;
    }
}
