package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.Value;

// The field a comparison was of, by the last part of its name, and the value the try sent it, if any
@Value
class ComparedField {

    private static final List<String> WOVEN = Arrays.asList("_persistence_get_", "$$_hibernate_read_");

    String name;
    String value;

    // The field sent the one value of the comparison's that only one field was sent
    static Optional<ComparedField> byValue(final Comparison comparison, final Map<String, String> body) {
        return FieldOfComparison.byValue(comparison, body)
                .map(path -> new ComparedField(lastPart(path), body.get(path)));
    }

    // The field named as the getter or field the comparison's value was read by: isActive and active are active
    static Optional<ComparedField> byRead(final Comparison comparison, final Map<String, String> body,
            final Set<String> names) {
        final String name = comparison.getRead() == null ? null : property(comparison.getRead());
        return name == null || !names.contains(name) ? Optional.empty()
                : Optional.of(new ComparedField(name, body.entrySet().stream().filter(field -> lastPart(field.getKey())
                        .equals(name)).map(Map.Entry::getValue).filter(Objects::nonNull).findFirst().orElse(null)));
    }

    // A getter a persistence library wove into an entity, as EclipseLink's _persistence_get_name, reads name
    static String property(final String read) {
        final Optional<String> woven = WOVEN.stream().filter(read::startsWith).findFirst();
        if (woven.isPresent() && read.length() > woven.get().length()) {
            return read.substring(woven.get().length());
        }
        return prefixOf(read).map(prefix -> read.substring(prefix.length(), prefix.length() + 1)
                .toLowerCase(Locale.ROOT) + read.substring(prefix.length() + 1)).orElse(read);
    }

    // A getter's name: get, is or has, then the property's name with its first letter upper case; or a woven getter's
    static boolean isGetter(final String read) {
        return prefixOf(read).isPresent() || WOVEN.stream().anyMatch(read::startsWith);
    }

    private static Optional<String> prefixOf(final String read) {
        return Stream.of("get", "is", "has")
                .filter(prefix -> read.length() > prefix.length() && read.startsWith(prefix)
                        && Character.isUpperCase(read.charAt(prefix.length())))
                .findFirst();
    }

    static String lastPart(final String path) {
        final String last = path.substring(path.lastIndexOf('.') + 1);
        final int index = last.indexOf('[');
        return index < 0 ? last : last.substring(0, index);
    }
}
