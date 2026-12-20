package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.Locale;
import lombok.Value;

/** A JSON document parsed from text, such as the request's body. */
@Value
public class ParsedJson implements Expression {

    Expression text;

    @Override
    public int size() {
        return 1 + text.size();
    }

    @Override
    public Expression with(final Substitution actual) {
        return new ParsedJson(text.with(actual));
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "json(%s)", text);
    }
}
