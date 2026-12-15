package io.github.fiftieshousewife.airgap.localstart.explore.entities;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.objectweb.asm.tree.AnnotationNode;

// The JPA annotations on a class or field, javax's or jakarta's, and the values given them
final class Annotated {

    private static final List<String> PACKAGES = Arrays.asList("Ljakarta/persistence/", "Ljavax/persistence/");

    private Annotated() {
    }

    // The JPA annotation of that simple name, such as Column, among those on a class or field
    static Optional<AnnotationNode> find(final List<AnnotationNode> on, final String simpleName) {
        return on == null ? Optional.empty() : on.stream()
                .filter(each -> PACKAGES.stream().anyMatch(at -> each.desc.equals(at + simpleName + ";")))
                .findFirst();
    }

    // The value given for that element; an enum's value is its constant's name
    static Optional<Object> value(final AnnotationNode annotation, final String element) {
        final List<Object> values = annotation.values;
        for (int at = 0; values != null && at + 1 < values.size(); at += 2) {
            if (element.equals(values.get(at))) {
                return Optional.of(plain(values.get(at + 1)));
            }
        }
        return Optional.empty();
    }

    // An enum's value comes as its type and its constant's name
    private static Object plain(final Object value) {
        return value instanceof String[] ? ((String[]) value)[1] : value;
    }
}
