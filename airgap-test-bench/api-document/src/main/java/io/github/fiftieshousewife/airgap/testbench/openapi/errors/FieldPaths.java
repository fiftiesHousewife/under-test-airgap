package io.github.fiftieshousewife.airgap.testbench.openapi.errors;

import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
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
    private static final Pattern ANY_INDEX = Pattern.compile("\\[\\d{1,6}]");
    private static final Pattern STEP_INDEX = Pattern.compile("(.+)\\[(\\d{1,6})]");
    private static final Pattern POINTER_INDEX = Pattern.compile("/(\\d{1,6})(?=/|$)");

    private FieldPaths() {
    }

    /**
     * @param step one step of a path, such as {@code order[2]} or {@code order}
     * @return the name it steps into, {@code order}
     */
    public static String nameOf(final String step) {
        final Matcher indexed = STEP_INDEX.matcher(step);
        return indexed.matches() ? indexed.group(1) : step;
    }

    /**
     * @param step one step of a path
     * @return the index of the list item it steps into, 2 for {@code order[2]}; none for a step into an object
     */
    public static Optional<Integer> indexOf(final String step) {
        final Matcher indexed = STEP_INDEX.matcher(step);
        return indexed.matches() ? Optional.of(Integer.parseInt(indexed.group(2))) : Optional.empty();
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
     * @return the field it means, found the first of these ways: the key it is, or the only key that ends in it; the
     *     same without its first indexes, as a list's first object item is keyed with none, {@code items.price}; the
     *     longest key it ends in, indexes aside, as Bean Validation's path for a method's parameter starts with the
     *     method's and the parameter's names; the key or the only key ending in its last name, as an unwrapped
     *     field's path holds a step its key doesn't
     */
    public static Optional<String> in(final String written, final Collection<String> sent) {
        final String path = of(written);
        final List<Supplier<Optional<String>>> ways = Arrays.asList(() -> keyedBy(path, sent),
                () -> keyedBy(FIRST_INDEX.matcher(path).replaceAll(""), sent),
                () -> endingIn(ANY_INDEX.matcher(path).replaceAll(""), sent), () -> keyedBy(lastName(path), sent));
        return ways.stream().map(Supplier::get).filter(Optional::isPresent).map(Optional::get).findFirst();
    }

    private static Optional<String> endingIn(final String plain, final Collection<String> sent) {
        return sent.stream().filter(key -> plain.endsWith("." + ANY_INDEX.matcher(key).replaceAll("")))
                .max(Comparator.comparingInt(String::length));
    }

    /**
     * @param path a field's path
     * @return its last name, its indexes left off: {@code price} for {@code items[0].price}, {@code tags} for {@code
     *     order.tags[1]}
     */
    public static String lastName(final String path) {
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
