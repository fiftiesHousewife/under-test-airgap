package io.github.fiftieshousewife.airgap.testbench.explore.paths.classes;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

// The text values of a class's annotations, visible at run time or not
final class AnnotationTexts {

    private AnnotationTexts() {
    }

    static Set<String> of(final ClassNode node) {
        final Set<String> texts = new HashSet<>();
        Stream.of(node.visibleAnnotations, node.invisibleAnnotations)
                .filter(each -> each != null)
                .flatMap(List::stream)
                .forEach(annotation -> addTexts(annotation, texts));
        return texts;
    }

    private static void addTexts(final AnnotationNode annotation, final Set<String> texts) {
        if (annotation.values == null) {
            return;
        }
        for (int value = 1; value < annotation.values.size(); value += 2) {
            if (annotation.values.get(value) instanceof String) {
                texts.add((String) annotation.values.get(value));
            }
        }
    }
}
