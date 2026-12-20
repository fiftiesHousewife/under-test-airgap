package io.github.fiftieshousewife.airgap.testbench.explore.paths.bodies;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdict;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdicts;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * A failed request traced to the error sites that hold the codes its response names, each with what the analysis said
 * of it for the body sent: agreed where it said the site fires, a defect in a reader where it said the site is clear or
 * couldn't decide, and a code no site holds. Every text the response holds is a code it may name, as an application
 * may put its codes under any name; a part of a site's code the analysis couldn't read, shown as {@code *}, matches any
 * text.
 */
public final class FailureTrace {

    private FailureTrace() {
    }

    /**
     * @param paths the ways to each error site the request's handler reaches
     * @param verdicts the verdicts for the body that was sent
     * @param response the response's text
     * @return each code the response names that a site holds, with the verdicts of its ways, as {@code agreed},
     *     {@code reader defect} or {@code no site}, by the code
     */
    public static Map<String, String> of(final List<PathTo> paths, final Verdicts verdicts, final String response) {
        final Map<String, String> traced = new LinkedHashMap<>();
        for (final String text : textsIn(response)) {
            final Set<Verdict> found = new LinkedHashSet<>();
            paths.stream().filter(path -> matches(path.getSite().code(), text)).forEach(path ->
                    found.add(verdicts.of(path)));
            outcome(found, text).ifPresent(outcome -> traced.put(text, outcome));
        }
        return traced;
    }

    private static Optional<String> outcome(final Set<Verdict> found, final String text) {
        if (found.isEmpty()) {
            return looksLikeACode(text) ? Optional.of("no site") : Optional.empty();
        }
        return Optional.of(found.contains(Verdict.FIRES) ? "agreed" : "reader defect");
    }

    static boolean matches(final String code, final String text) {
        if (code == null || code.replace("*", "").isEmpty()) {
            return false;
        }
        final List<String> pieces = new ArrayList<>();
        for (final String piece : code.split("\\*", -1)) {
            pieces.add(Pattern.quote(piece));
        }
        return Pattern.matches(String.join(".*", pieces), text);
    }

    // A text with no spaces and a dot, as error.msg.client.not.found, where no site holds it
    private static boolean looksLikeACode(final String text) {
        return text.indexOf('.') > 0 && text.indexOf(' ') < 0 && text.length() < 200;
    }

    private static Set<String> textsIn(final String response) {
        final Set<String> texts = new LinkedHashSet<>();
        try {
            addTexts(JsonText.parse(response), texts);
        } catch (IllegalArgumentException notJson) {
            texts.add(response.trim().toLowerCase(Locale.ROOT).isEmpty() ? "" : response.trim());
        }
        texts.remove("");
        return texts;
    }

    private static void addTexts(final Object value, final Set<String> texts) {
        if (value instanceof String) {
            texts.add((String) value);
        } else if (value instanceof Map) {
            addAll(((Map<?, ?>) value).values(), texts);
        } else if (value instanceof Collection) {
            addAll((Collection<?>) value, texts);
        }
    }

    private static void addAll(final Collection<?> values, final Set<String> texts) {
        new ArrayList<>(values).forEach(each -> addTexts(each, texts));
    }
}
