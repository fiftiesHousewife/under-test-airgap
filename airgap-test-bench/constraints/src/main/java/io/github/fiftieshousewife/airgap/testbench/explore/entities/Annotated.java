package io.github.fiftieshousewife.airgap.testbench.explore.entities;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.objectweb.asm.tree.AnnotationNode;

// The JPA annotations on a class or field, javax's or jakarta's, and the values given them. ASM keeps an annotation's
// values as one list of each element's name followed by its value, and an enum's value as its type and its constant
final class Annotated {

    private static final List<String> JPA_PACKAGES = Arrays.asList("Ljakarta/persistence/", "Ljavax/persistence/");
    private static final int ENUM_CONSTANT = 1;

    private Annotated() {
    }

    static Optional<AnnotationNode> find(final List<AnnotationNode> annotations, final String jpaSimpleName) {
        return Optional.ofNullable(annotations)
                .flatMap(present -> present.stream()
                        .filter(annotation -> isJpa(annotation, jpaSimpleName))
                        .findFirst());
    }

    static Optional<Object> value(final AnnotationNode annotation, final String element) {
        final List<Object> namesAndValues = annotation.values == null ? Collections.emptyList() : annotation.values;
        return IntStream.range(0, namesAndValues.size() / 2)
                .map(pair -> pair * 2)
                .filter(nameAt -> element.equals(namesAndValues.get(nameAt)))
                .mapToObj(nameAt -> enumAsItsConstant(namesAndValues.get(nameAt + 1)))
                .findFirst();
    }

    private static boolean isJpa(final AnnotationNode annotation, final String simpleName) {
        return JPA_PACKAGES.stream()
                .anyMatch(jpaPackage -> annotation.desc.equals(jpaPackage + simpleName + ";"));
    }

    private static Object enumAsItsConstant(final Object value) {
        return value instanceof String[] ? ((String[]) value)[ENUM_CONSTANT] : value;
    }
}
