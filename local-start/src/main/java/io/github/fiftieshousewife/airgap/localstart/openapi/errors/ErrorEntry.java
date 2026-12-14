package io.github.fiftieshousewife.airgap.localstart.openapi.errors;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// One error a response holds: the field it names, as the response has it, empty if it names none; its texts, one to a
// line; and the object it was read from
final class ErrorEntry {

    private static final Pattern KEY_DOTS = Pattern.compile("(?<=\\p{Alpha})\\.(?=\\p{Alpha})");

    private final String name;
    private final String texts;
    private final Map<?, ?> fields;

    ErrorEntry(final String name, final String texts, final Map<?, ?> fields) {
        this.name = name;
        this.texts = texts;
        this.fields = fields;
    }

    String getName() {
        return name;
    }

    String getTexts() {
        return texts;
    }

    Map<?, ?> getFields() {
        return fields;
    }

    // Whether its texts say what the pattern matches, a message key's words (supported.only.for) read as words too
    boolean says(final Pattern saying) {
        return saying.matcher(texts).find() || saying.matcher(KEY_DOTS.matcher(texts).replaceAll(" ")).find();
    }

    // Whether a value in the error's details is the value sent, as text or as the same number: an error that echoes a
    // field's value, as Spring's rejectedValue does, rejects that value
    boolean holds(final String sent) {
        return !sent.isEmpty() && holds(fields, sent);
    }

    private static boolean holds(final Object node, final String sent) {
        if (node instanceof Map) {
            return ((Map<?, ?>) node).values().stream().anyMatch(value -> holds(value, sent));
        }
        if (node instanceof Collection) {
            return ((Collection<?>) node).stream().anyMatch(value -> holds(value, sent));
        }
        return node != null && isSent(node, sent);
    }

    private static boolean isSent(final Object value, final String sent) {
        return sent.equals(String.valueOf(value)) || value instanceof Number && isSameNumber(value, sent);
    }

    private static boolean isSameNumber(final Object number, final String sent) {
        try {
            return new BigDecimal(String.valueOf(number)).compareTo(new BigDecimal(sent)) == 0;
        } catch (NumberFormatException notANumber) {
            return false;
        }
    }

    // The field among those given that the name stands for: the name itself; or, for a path such as bean validation
    // gives (create.order.title), its last part; in any case, as ASP.NET Core gives a field's name with a capital
    Optional<String> among(final Collection<String> known) {
        final String last = lastPart();
        return known.stream().filter(name::equals).findFirst()
                .map(Optional::of).orElseGet(() -> known.stream().filter(last::equals).findFirst())
                .map(Optional::of).orElseGet(() -> known.stream().filter(each -> sameIgnoringCase(each, name)
                        || sameIgnoringCase(each, last)).findFirst());
    }

    String lastPart() {
        return name.substring(name.lastIndexOf('.') + 1);
    }

    // The first field the texts quote, as Jackson's "Unrecognized field \"legacyFee\"" does before it lists the
    // fields it knows
    Optional<String> firstQuoted(final Collection<String> known) {
        return known.stream().filter(field -> quotedAt(field) >= 0).min(Comparator.comparingInt(this::quotedAt));
    }

    // The field whose name comes just before the word, as login does in an error typed login-already-used
    Optional<String> namedBefore(final Collection<String> known, final String word) {
        return known.stream().filter(field -> Pattern.compile("(?i)\\b" + Pattern.quote(field) + "[ _-]+"
                + Pattern.quote(word)).matcher(texts).find()).findFirst();
    }

    private int quotedAt(final String field) {
        final Matcher quoted = Pattern.compile("[\"'`]" + Pattern.quote(field) + "[\"'`]").matcher(texts);
        return quoted.find() ? quoted.start() : -1;
    }

    private static boolean sameIgnoringCase(final String one, final String other) {
        return Pattern.compile(Pattern.quote(other), Pattern.CASE_INSENSITIVE).matcher(one).matches();
    }
}
