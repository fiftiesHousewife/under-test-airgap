package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import io.github.fiftieshousewife.airgap.testbench.types.JavaTypes;
import io.github.fiftieshousewife.airgap.testbench.words.Numbers;
import java.util.Arrays;
import java.util.List;

// Whether a field of a type takes a value: a number field numbers and a true-or-false field true or false; any other
// field any value, as an enum's constant is sent as its name only in a text field
final class TakenByType {

    private static final List<String> NUMBER_TYPES = Arrays.asList("integer", "number");
    private static final List<String> BOOLEANS = Arrays.asList("true", "false");

    private TakenByType() {
    }

    static boolean takes(final String type, final String value) {
        if (NUMBER_TYPES.contains(type)) {
            return Numbers.isNumber(value);
        }
        if ("boolean".equals(type)) {
            return BOOLEANS.contains(value);
        }
        return isText(type);
    }

    private static boolean isText(final String type) {
        return type == null || type.isEmpty() || "string".equals(type) || JavaTypes.isText(type);
    }
}
