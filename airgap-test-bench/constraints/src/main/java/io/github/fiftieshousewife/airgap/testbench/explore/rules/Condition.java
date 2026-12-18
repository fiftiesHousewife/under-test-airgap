package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import lombok.Value;

/**
 * Another field of the body, by its path, and the values of it under which a rule holds; with no values, the rule holds
 * whenever that field is sent, or, where the condition is that it isn't, whenever it is left out: a field needed
 * while another is left out is one of the two the body must hold at least one of.
 */
@Value
public class Condition {

    String path;
    List<String> values;
    boolean left;

    /**
     * @param path another field's whole path
     * @param values the values of it under which the rule holds; none for whenever it is sent
     */
    public Condition(final String path, final List<String> values) {
        this(path, values, false);
    }

    private Condition(final String path, final List<String> values, final boolean left) {
        this.path = path;
        this.values = values;
        this.left = left;
    }

    /**
     * @param path another field's whole path
     * @return the condition that the field is sent, whatever its value
     */
    public static Condition sent(final String path) {
        return new Condition(path, Collections.emptyList());
    }

    /**
     * @param path another field's whole path
     * @return the condition that the field is left out
     */
    public static Condition notSent(final String path) {
        return new Condition(path, Collections.emptyList(), true);
    }

    /**
     * @param other the path the field has in the create
     * @return the same condition on that path
     */
    public Condition onPath(final String other) {
        return new Condition(other, values, left);
    }

    /**
     * @param sent the values being chosen for a request
     * @return whether that field is sent one of the values, or sent at all where the condition holds none
     */
    public boolean isMetBy(final RequestValues sent) {
        final Optional<String> value = sent.valueOf(FieldPath.of(path));
        if (left) {
            return !value.isPresent();
        }
        return values.isEmpty() ? value.isPresent() : value.filter(values::contains).isPresent();
    }

    /**
     * @return the condition in words, such as {@code groupId sent}, {@code clientId not sent} or {@code rateType in
     *     [2]}
     */
    public String shown() {
        if (left) {
            return path + " not sent";
        }
        return values.isEmpty() ? path + " sent" : path + " in " + values;
    }
}
