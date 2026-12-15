package io.github.fiftieshousewife.airgap.localstart.explore.comparisons;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Value;

// The field a comparison was of, by the last part of its name, and the value the try sent it, if any
@Value
class ComparedField {

    String name;
    String value;

    // The field sent the one value of the comparison's that only one field was sent
    static Optional<ComparedField> byValue(final Comparison comparison, final Map<String, String> body) {
        for (final String value : comparison.getValues()) {
            final List<String> fields = value == null || value.isEmpty() ? Collections.emptyList()
                    : body.entrySet().stream().filter(field -> value.equals(field.getValue()))
                    .map(Map.Entry::getKey).collect(Collectors.toList());
            if (fields.size() == 1) {
                return Optional.of(new ComparedField(lastPart(fields.get(0)), value));
            }
        }
        return Optional.empty();
    }

    // The field named as the getter or field the comparison's value was read by: isActive and active are active
    static Optional<ComparedField> byRead(final Comparison comparison, final Map<String, String> body,
            final Set<String> names) {
        final String name = comparison.getRead() == null ? null : property(comparison.getRead());
        return name == null || !names.contains(name) ? Optional.empty()
                : Optional.of(new ComparedField(name, body.entrySet().stream().filter(field -> lastPart(field.getKey())
                        .equals(name)).map(Map.Entry::getValue).filter(Objects::nonNull).findFirst().orElse(null)));
    }

    static String property(final String read) {
        for (final String prefix : new String[] {"get", "is", "has"}) {
            if (read.length() > prefix.length() && read.startsWith(prefix)
                    && Character.isUpperCase(read.charAt(prefix.length()))) {
                return read.substring(prefix.length(), prefix.length() + 1).toLowerCase(Locale.ROOT)
                        + read.substring(prefix.length() + 1);
            }
        }
        return read;
    }

    static String lastPart(final String path) {
        final String last = path.substring(path.lastIndexOf('.') + 1);
        final int index = last.indexOf('[');
        return index < 0 ? last : last.substring(0, index);
    }
}
