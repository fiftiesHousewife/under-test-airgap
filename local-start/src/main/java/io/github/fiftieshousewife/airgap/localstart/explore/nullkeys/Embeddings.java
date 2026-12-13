package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

// The embedded object a getter of an entity returns, read from the class files' JPA annotations, javax or jakarta: the
// field the getter reads, directly or through the accessor a weaving JPA provider adds, marked @Embedded; the entity's
// table, by @Table or its class's name; and the embedded class's columns, by @Column or each field's name
final class Embeddings {

    private static final String WOVEN_GETTER = "_persistence_get_";
    private final ClassFiles classFiles;

    Embeddings(final ClassFiles classFiles) {
        this.classFiles = classFiles;
    }

    Optional<EmbeddedColumns> returnedBy(final MethodInsnNode call) {
        return classFiles.named(call.owner).filter(entity -> annotated(entity.visibleAnnotations, "Entity"))
                .flatMap(entity -> entity.methods.stream().filter(method -> method.name.equals(call.name)
                        && method.desc.equals(call.desc)).findFirst().flatMap(Embeddings::fieldRead)
                        .flatMap(name -> embedded(entity, name)));
    }

    private static Optional<String> fieldRead(final MethodNode getter) {
        return StreamSupport.stream(getter.instructions.spliterator(), false).map(Embeddings::fieldOf)
                .filter(Optional::isPresent).map(Optional::get).findFirst();
    }

    private static Optional<String> fieldOf(final AbstractInsnNode each) {
        if (each.getOpcode() == Opcodes.GETFIELD) {
            return Optional.of(((FieldInsnNode) each).name);
        }
        return each instanceof MethodInsnNode && ((MethodInsnNode) each).name.startsWith(WOVEN_GETTER)
                ? Optional.of(((MethodInsnNode) each).name.substring(WOVEN_GETTER.length())) : Optional.empty();
    }

    private Optional<EmbeddedColumns> embedded(final ClassNode entity, final String name) {
        return entity.fields.stream().filter(field -> field.name.equals(name)
                && annotated(field.visibleAnnotations, "Embedded")).findFirst()
                .flatMap(field -> classFiles.named(Type.getType(field.desc).getInternalName()))
                .map(object -> new EmbeddedColumns(tableOf(entity), columnsOf(object)));
    }

    private static String tableOf(final ClassNode entity) {
        final String simple = entity.name.substring(entity.name.lastIndexOf('/') + 1);
        return named(entity.visibleAnnotations, "Table").orElse(simple.toLowerCase(Locale.ROOT));
    }

    private static List<String> columnsOf(final ClassNode object) {
        return object.fields.stream().filter(Embeddings::isColumn)
                .map(field -> named(field.visibleAnnotations, "Column").orElse(field.name))
                .collect(Collectors.toList());
    }

    private static boolean isColumn(final FieldNode field) {
        return (field.access & (Opcodes.ACC_STATIC | Opcodes.ACC_TRANSIENT)) == 0 && !isAdded(field);
    }

    // A field the JPA provider's weaving added, or one the application marks as kept out of the table
    private static boolean isAdded(final FieldNode field) {
        return field.name.startsWith("_persistence") || annotated(field.visibleAnnotations, "Transient");
    }

    private static boolean annotated(final List<AnnotationNode> annotations, final String simple) {
        return annotationOf(annotations, simple).isPresent();
    }

    private static Optional<String> named(final List<AnnotationNode> annotations, final String simple) {
        return annotationOf(annotations, simple).flatMap(ParameterNames::named);
    }

    private static Optional<AnnotationNode> annotationOf(final List<AnnotationNode> annotations, final String simple) {
        return (annotations == null ? Collections.<AnnotationNode>emptyList() : annotations).stream()
                .filter(each -> each.desc.endsWith("/persistence/" + simple + ";")).findFirst();
    }
}
