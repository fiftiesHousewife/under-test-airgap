package io.github.fiftieshousewife.airgap.localstart.openapi.errors;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A field's path, as an error writes it, in the form the explorer keys a body's fields by, {@code items[0].price}:
 * Bean Validation's and Spring's form as it is; Jackson's reference chain, {@code Order["items"]->ArrayList[0]->
 * Item["price"]}; Gson's {@code $.items[0].price}; and a JSON pointer, RFC 7807's and RFC 9457's {@code
 * #/items/0/price}.
 */
public final class FieldPaths {

    private static final Pattern CHAIN_STEP = Pattern.compile("\\[\\\\?\"([^\"\\\\]{1,80})\\\\?\"]|\\[(\\d{1,6})]");
    private static final Pattern CHAIN_START = Pattern.compile("\\[\\\\?\"");
    private static final Pattern GSON_ROOT = Pattern.compile("^\\$\\.?");
    private static final Pattern FIRST_INDEX = Pattern.compile("\\[0](?=\\.)");
    private static final Pattern POINTER_INDEX = Pattern.compile("/(\\d{1,6})(?=/|$)");

    private FieldPaths() {
    }

    /**
     * @param written the path as the error writes it
     * @return the path as the explorer keys a field by
     */
    public static String of(final String written) {
        final String path = written.trim();
        if (CHAIN_START.matcher(path).find()) {
            return chained(path);
        }
        if (path.startsWith("$")) {
            return GSON_ROOT.matcher(path).replaceFirst("");
        }
        return path.startsWith("#/") || path.startsWith("/") ? pointed(path.substring(path.indexOf('/'))) : path;
    }

    /**
     * @param written the path as the error writes it
     * @param sent the keys of the fields a try sent
     * @return the field it means: the one keyed by it, else the only one whose path ends in it, else the same for
     *     its last name, as an unwrapped field's path holds a step its key doesn't; a list's first object item is
     *     keyed with no index, {@code items.price}, so the path is tried without its first indexes too
     */
    public static Optional<String> in(final String written, final Collection<String> sent) {
        final String path = of(written);
        final String firstItems = FIRST_INDEX.matcher(path).replaceAll("");
        final String lastName = lastName(path);
        for (final String each : Arrays.asList(path, firstItems, lastName)) {
            final Optional<String> found = keyedBy(each, sent);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    // The path's last name, its indexes left off: price for items[0].price, tags for order.tags[1]
    private static String lastName(final String path) {
        final int index = path.indexOf('[', path.lastIndexOf('.') + 1);
        final String last = path.substring(path.lastIndexOf('.') + 1);
        return index < 0 ? last : path.substring(path.lastIndexOf('.') + 1, index);
    }

    private static Optional<String> keyedBy(final String path, final Collection<String> sent) {
        if (sent.contains(path)) {
            return Optional.of(path);
        }
        final List<String> ending = sent.stream().filter(key -> key.endsWith("." + path)).collect(Collectors.toList());
        return ending.size() == 1 ? Optional.of(ending.get(0)) : Optional.empty();
    }

    // Each step after a slash, unescaped as RFC 6901 sets out: an index as [0], a name after a dot but first
    private static String pointed(final String pointer) {
        final String indexed = POINTER_INDEX.matcher(pointer).replaceAll("[$1]");
        final String dotted = indexed.startsWith("/") ? indexed.substring(1) : indexed;
        return dotted.replace('/', '.').replace("~1", "/").replace("~0", "~");
    }

    private static String chained(final String chain) {
        final StringBuilder path = new StringBuilder();
        final Matcher step = CHAIN_STEP.matcher(chain);
        while (step.find()) {
            path.append(stepOf(step, path.length() == 0));
        }
        return path.toString();
    }

    // An index as [0]; a field's name after a dot, except the first
    private static String stepOf(final Matcher step, final boolean first) {
        if (step.group(1) == null) {
            return "[" + step.group(2) + "]";
        }
        return first ? step.group(1) : "." + step.group(1);
    }
}
