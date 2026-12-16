package io.github.fiftieshousewife.airgap.testbench.explore.declared;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.types.JavaTypes;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;

// Each property of a body's class and its superclasses on the class path, by the name it is sent by: the field's,
// or the one Jackson's @JsonProperty or Gson's @SerializedName gives it; with the constraints its field declares. A
// subclass's field comes first
final class BodyProperties {

    private static final List<String> RENAMES = Arrays.asList(
            "Lcom/fasterxml/jackson/annotation/JsonProperty;", "Lcom/google/gson/annotations/SerializedName;");
    private static final String TEXT = "Ljava/lang/String;";
    private static final String FORMATTED = "Lcom/fasterxml/jackson/annotation/JsonFormat;";
    private final ClassFiles classes;

    BodyProperties(final ClassFiles classes) {
        this.classes = classes;
    }

    Map<String, Declared> of(final ClassNode body) {
        final Map<String, Declared> properties = new LinkedHashMap<>();
        Optional<ClassNode> type = Optional.of(body);
        while (type.isPresent()) {
            type.get().fields.stream().filter(field -> (field.access & Opcodes.ACC_STATIC) == 0)
                    .forEach(field -> properties.putIfAbsent(nameOf(field), declared(field)));
            type = Optional.ofNullable(type.get().superName).filter(name -> !name.startsWith("java/"))
                    .flatMap(classes::named);
        }
        return properties;
    }

    private static String nameOf(final FieldNode field) {
        return annotations(field).stream().filter(each -> RENAMES.contains(each.desc) && each.values != null
                && each.values.size() >= 2 && "value".equals(each.values.get(0)))
                .map(each -> String.valueOf(each.values.get(1))).filter(name -> !name.isEmpty()).findFirst()
                .orElse(field.name);
    }

    private static Declared declared(final FieldNode field) {
        Declared declared = typed(field);
        for (final AnnotationNode each : annotations(field)) {
            final Optional<String> name = ConstraintLimits.nameOf(each);
            if (name.isPresent()) {
                declared = declared.and(new Declared(ConstraintLimits.isRequired(name.get()),
                        ConstraintLimits.of(name.get(), each, TEXT.equals(field.desc)), Collections.emptyList()));
            }
        }
        return declared;
    }

    // The JSON type its Java type is read as, and the format it gives the field (see JavaTypes): a date Jackson reads
    // only as ISO writes it, having no @JsonFormat to give it another pattern, a UUID, a currency, a locale
    private static Declared typed(final FieldNode field) {
        final boolean formatted = annotations(field).stream().anyMatch(each -> FORMATTED.equals(each.desc));
        final String java = Type.getType(field.desc).getClassName();
        final Map<String, String> limits = new LinkedHashMap<>();
        JavaTypes.jsonOf(java).ifPresent(json -> limits.put("type", json));
        JavaTypes.formatOf(java, formatted).ifPresent(format -> limits.put("format", format));
        return new Declared(false, limits, Collections.<String>emptyList());
    }

    private static List<AnnotationNode> annotations(final FieldNode field) {
        return field.visibleAnnotations == null ? Collections.emptyList() : field.visibleAnnotations;
    }
}
