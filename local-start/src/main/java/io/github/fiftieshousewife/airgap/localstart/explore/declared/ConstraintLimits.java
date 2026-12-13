package io.github.fiftieshousewife.airgap.localstart.explore.declared;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.objectweb.asm.tree.AnnotationNode;

// The limits one Bean Validation constraint puts on a property's value, in the API document's words (see
// AllowedValues): javax's, jakarta's and Hibernate Validator's alike, by the annotation's simple name. A value the
// annotation leaves at its default isn't in its class file, and puts no limit. A length is a limit only on text, as a
// collection's size isn't one
final class ConstraintLimits {

    private static final List<String> PACKAGES = Arrays.asList("Ljavax/validation/constraints/",
            "Ljakarta/validation/constraints/", "Lorg/hibernate/validator/constraints/");
    private static final List<String> REQUIRED = Arrays.asList("NotNull", "NotBlank", "NotEmpty");
    private static final Map<String, Function<Map<String, Object>, Map<String, String>>> ON_TEXT = new HashMap<>();
    private static final Map<String, Function<Map<String, Object>, Map<String, String>>> LIMITS = new HashMap<>();

    static {
        ON_TEXT.put("Size", ConstraintLimits::lengths);
        ON_TEXT.put("Length", ConstraintLimits::lengths);
        ON_TEXT.put("NotBlank", ignored -> limit("minLength", "1"));
        ON_TEXT.put("NotEmpty", ignored -> limit("minLength", "1"));
        LIMITS.put("Min", values -> renamed(values, "value", "minimum"));
        LIMITS.put("Max", values -> renamed(values, "value", "maximum"));
        LIMITS.put("Range", values -> both(renamed(values, "min", "minimum"), renamed(values, "max", "maximum")));
        LIMITS.put("DecimalMin", values -> bound(values, "minimum", "exclusiveMinimum"));
        LIMITS.put("DecimalMax", values -> bound(values, "maximum", "exclusiveMaximum"));
        LIMITS.put("Positive", ignored -> limit("exclusiveMinimum", "0"));
        LIMITS.put("PositiveOrZero", ignored -> limit("minimum", "0"));
        LIMITS.put("Negative", ignored -> limit("exclusiveMaximum", "0"));
        LIMITS.put("NegativeOrZero", ignored -> limit("maximum", "0"));
        LIMITS.put("Pattern", values -> renamed(values, "regexp", "pattern"));
    }

    private ConstraintLimits() {
    }

    // The constraint's simple name, if the annotation is one of Bean Validation's or Hibernate Validator's
    static Optional<String> nameOf(final AnnotationNode annotation) {
        return PACKAGES.stream().filter(annotation.desc::startsWith).findFirst()
                .map(place -> annotation.desc.substring(place.length(), annotation.desc.length() - 1));
    }

    static boolean isRequired(final String name) {
        return REQUIRED.contains(name);
    }

    static Map<String, String> of(final String name, final AnnotationNode annotation, final boolean text) {
        final Map<String, Object> values = new HashMap<>();
        final List<Object> pairs = annotation.values == null ? Collections.emptyList() : annotation.values;
        for (int at = 0; at + 1 < pairs.size(); at += 2) {
            values.put(String.valueOf(pairs.get(at)), pairs.get(at + 1));
        }
        final Function<Map<String, Object>, Map<String, String>> none = ignored -> Collections.emptyMap();
        return (text ? ON_TEXT.getOrDefault(name, LIMITS.getOrDefault(name, none)) : LIMITS.getOrDefault(name, none))
                .apply(values);
    }

    private static Map<String, String> lengths(final Map<String, Object> values) {
        return both(renamed(values, "min", "minLength"), renamed(values, "max", "maxLength"));
    }

    // A decimal bound, exclusive where the annotation says it is
    private static Map<String, String> bound(final Map<String, Object> values, final String key,
            final String exclusive) {
        return renamed(values, "value", Boolean.FALSE.equals(values.get("inclusive")) ? exclusive : key);
    }

    private static Map<String, String> renamed(final Map<String, Object> values, final String from, final String to) {
        return values.containsKey(from) ? limit(to, String.valueOf(values.get(from))) : Collections.emptyMap();
    }

    private static Map<String, String> both(final Map<String, String> one, final Map<String, String> other) {
        final Map<String, String> both = new HashMap<>(one);
        both.putAll(other);
        return both;
    }

    private static Map<String, String> limit(final String key, final String value) {
        return Collections.singletonMap(key, value);
    }
}
