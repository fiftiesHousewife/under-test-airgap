package io.github.fiftieshousewife.airgap.testbench.explore.creates.text;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * The message a failure's console line and result show: in a JSON body, the first value written as a sentence, with a
 * space, of the first error its errors hold, else of the body, as the first is about the request and the body's most
 * often general, "The request was invalid". Any other text is shown as it is.
 */
public final class FailureMessage {

    private FailureMessage() {
    }

    /**
     * @param text a failure's text
     * @return its message
     */
    public static String of(final String text) {
        return parsed(text).flatMap(FailureMessage::sentenceIn).orElse(text);
    }

    private static Optional<String> sentenceIn(final Object node) {
        if (!(node instanceof Map)) {
            return Optional.empty();
        }
        final Object errors = ((Map<?, ?>) node).get("errors");
        final Optional<String> inner = errors instanceof Collection
                ? ((Collection<?>) errors).stream().findFirst().flatMap(FailureMessage::sentenceIn) : Optional.empty();
        return inner.isPresent() ? inner : ((Map<?, ?>) node).values().stream().filter(String.class::isInstance)
                .map(String.class::cast).filter(value -> value.trim().contains(" ")).findFirst();
    }

    private static Optional<Object> parsed(final String text) {
        try {
            return Optional.ofNullable(JsonText.parse(text));
        } catch (IllegalArgumentException notJson) {
            return Optional.empty();
        }
    }
}
