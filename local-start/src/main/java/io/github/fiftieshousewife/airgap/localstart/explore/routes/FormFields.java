package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A form's fields: its inputs, selects and text areas, by name, with the values the page gives them (none where a
// template fills one in), its hidden ones marked, and those its scripts name; but no button or file upload, which a
// person doesn't type. And its named buttons, each with what a browser sends when it is pressed, but one whose words
// say it only leaves the form, such as a cancel. A button element with no type is a submit button.
final class FormFields {

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.DOTALL;
    private static final Pattern FIELD = Pattern.compile("<(?:input|select|textarea|(button))\\b([^>]*)>", FLAGS);
    private static final Set<String> LEAVES = new HashSet<>(Arrays.asList("cancel", "back", "reset", "close", "logout",
            "exit"));
    private static final List<String> SEND_NO_VALUE = Arrays.asList("submit", "button", "image", "reset", "file");

    private FormFields() {
    }

    // Gives the route the form's fields; returns its named buttons, each with the fields a browser sends for it: its
    // name and value, or for an image, the point clicked
    static Map<String, Map<String, String>> read(final String form, final Route route) {
        final Map<String, Map<String, String>> buttons = new LinkedHashMap<>();
        final Matcher field = FIELD.matcher(form);
        while (field.find()) {
            final String attributes = field.group(2);
            final String name = PageReader.attribute(attributes, "name");
            final String type = typeOf(field.group(1) != null, PageReader.attribute(attributes, "type"));
            if (isPressed(name, type)) {
                buttons.put(name, sent(name, type, PageReader.attribute(attributes, "value")));
            } else if (!name.isEmpty() && !SEND_NO_VALUE.contains(type)) {
                added(route, "hidden".equals(type)).accept(name,
                        Templates.value(PageReader.attribute(attributes, "value")));
            }
        }
        PageReader.named(form).forEach(name -> route.addField(name, ""));
        return buttons;
    }

    private static BiConsumer<String, String> added(final Route route, final boolean hidden) {
        return hidden ? route::addHidden : route::addField;
    }

    // In lower case; a button element with no type is a submit button
    private static String typeOf(final boolean button, final String type) {
        return type.isEmpty() && button ? "submit" : type.toLowerCase(Locale.ROOT);
    }

    private static boolean isPressed(final String name, final String type) {
        return !name.isEmpty() && ("submit".equals(type) || "image".equals(type)) && !Words.saysAny(name, LEAVES);
    }

    private static Map<String, String> sent(final String name, final String type, final String value) {
        final Map<String, String> sent = new LinkedHashMap<>();
        if ("image".equals(type)) {
            sent.put(name + ".x", "1");
            sent.put(name + ".y", "1");
        } else {
            sent.put(name, value);
        }
        return sent;
    }
}
