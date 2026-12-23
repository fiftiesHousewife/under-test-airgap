package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import java.util.Set;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Opcodes;

// Collects the text of each value of the annotations on a class
final class AnnotationTexts extends ClassVisitor {

    private final Set<String> values;

    AnnotationTexts(final Set<String> values) {
        super(Opcodes.ASM9);
        this.values = values;
    }

    @Override
    public AnnotationVisitor visitAnnotation(final String descriptor, final boolean visible) {
        return new AnnotationVisitor(Opcodes.ASM9) {
            @Override
            public void visit(final String name, final Object value) {
                if (value instanceof String) {
                    values.add((String) value);
                }
            }
        };
    }
}
