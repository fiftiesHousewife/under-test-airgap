package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.Locale;
import lombok.Value;

/**
 * A read of a member of a JSON object, by the member's name: its value, or whether the object has it. The object is
 * the request's body, or a read of it.
 */
@Value
public class JsonRead implements Expression {

    Expression name;
    Expression object;
    boolean presence;

    @Override
    public int size() {
        return 1 + name.size() + object.size();
    }

    @Override
    public Expression with(final Substitution actual) {
        return new JsonRead(name.with(actual), object.with(actual), presence);
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, presence ? "%s has %s" : "%s[%s]", object, name);
    }
}
