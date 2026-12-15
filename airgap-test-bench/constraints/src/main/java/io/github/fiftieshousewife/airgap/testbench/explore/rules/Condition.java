package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import java.util.List;
import java.util.Map;
import lombok.Value;

/** Another field of the body, by its path, and the values of it under which a rule holds. */
@Value
public class Condition {

    String path;
    List<String> values;

    /**
     * @param body the body being chosen, by each field's path
     * @return whether that field is sent one of the values
     */
    public boolean isMetBy(final Map<String, String> body) {
        return values.contains(body.get(path));
    }
}
