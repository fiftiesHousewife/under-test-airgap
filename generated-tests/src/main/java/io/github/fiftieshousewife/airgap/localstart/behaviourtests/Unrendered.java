package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

// Whether a behaviour sent a page template's text as it stands, such as ${pet.id}, *{id} or __${i}__, in its address,
// its form's values or its body, each decoded. Only the rendered page holds that value, so no test is written for it:
// a file of behaviours kept from before the explorer left such text out can still hold some. Nor is one written for a
// behaviour whose path held a part in braces with no value: its address names a part, {clientId}, that is neither
// among its values nor given by the settings, or the path it ended at still holds one.
final class Unrendered {

    private static final Pattern EXPRESSION = Pattern.compile("[$*#]\\{");

    private Unrendered() {
    }

    // Whether a test can be written for it: it sent no template's text and left no part of its path in braces
    static boolean isFilledIn(final Map<?, ?> behaviour) {
        return !holdsTemplateText(behaviour) && !holdsUnfilledPath(behaviour);
    }

    static boolean holdsTemplateText(final Map<?, ?> behaviour) {
        return EXPRESSION.matcher(decoded(Values.text(behaviour, "address", "")) + " " + behaviour.get("values") + " "
                + decoded(Values.text(behaviour, "body", ""))).find();
    }

    static boolean holdsUnfilledPath(final Map<?, ?> behaviour) {
        final Object values = behaviour.get("values");
        final Collection<?> named = values instanceof Map ? ((Map<?, ?>) values).keySet() : Collections.emptySet();
        final List<String> given = Values.texts(behaviour, "given");
        return !Urls.unfilled(pathOf(behaviour, "ended_at")).isEmpty() || Urls.unfilled(pathOf(behaviour, "address"))
                .stream().anyMatch(name -> !named.contains(name) && !given.contains(name));
    }

    private static String pathOf(final Map<?, ?> behaviour, final String key) {
        return Values.text(behaviour, key, "").split("\\?", 2)[0];
    }

    private static String decoded(final String text) {
        try {
            return URLDecoder.decode(text, "UTF-8");
        } catch (UnsupportedEncodingException | IllegalArgumentException notEncoded) {
            return text;
        }
    }
}
