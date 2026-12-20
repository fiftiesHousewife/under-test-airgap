package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.Locale;
import lombok.Value;

/** A field of an object, by its name. */
@Value
public class FieldOf implements Expression {

    String name;
    Expression receiver;

    @Override
    public int size() {
        return 1 + receiver.size();
    }

    @Override
    public Expression with(final Substitution actual) {
        return of(name, receiver.with(actual));
    }

    /**
     * @param name the field's name
     * @param receiver the object it is read from
     * @return what the object's constructor stored in the field, where the object was made with one known; else the
     *     field read
     */
    public static Expression of(final String name, final Expression receiver) {
        if (receiver instanceof Made && ((Made) receiver).getFields().containsKey(name)) {
            return ((Made) receiver).getFields().get(name);
        }
        return new FieldOf(name, receiver);
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%s.%s", receiver, name);
    }
}
