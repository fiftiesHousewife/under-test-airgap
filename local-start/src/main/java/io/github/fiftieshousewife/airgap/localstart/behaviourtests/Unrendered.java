package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.Map;
import java.util.regex.Pattern;

// Whether a behaviour sent a page template's text as it stands, such as ${pet.id}, *{id} or __${i}__, in its address,
// its form's values or its body, each decoded. Only the rendered page holds that value, so no test is written for it:
// a file of behaviours kept from before the explorer left such text out can still hold some.
final class Unrendered {

    private static final Pattern EXPRESSION = Pattern.compile("[$*#]\\{");

    private Unrendered() {
    }

    static boolean holdsTemplateText(final Map<?, ?> behaviour) {
        return EXPRESSION.matcher(decoded(Values.text(behaviour, "address", "")) + " " + behaviour.get("values") + " "
                + decoded(Values.text(behaviour, "body", ""))).find();
    }

    private static String decoded(final String text) {
        try {
            return URLDecoder.decode(text, "UTF-8");
        } catch (UnsupportedEncodingException | IllegalArgumentException notEncoded) {
            return text;
        }
    }
}
