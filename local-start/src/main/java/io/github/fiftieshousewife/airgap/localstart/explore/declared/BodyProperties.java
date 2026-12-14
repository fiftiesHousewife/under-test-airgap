package io.github.fiftieshousewife.airgap.localstart.explore.declared;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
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
    private static final List<String> ISO_DATES = Arrays.asList("Ljava/time/LocalDate;", "Ljava/time/LocalDateTime;",
            "Ljava/time/OffsetDateTime;", "Ljava/time/ZonedDateTime;", "Ljava/time/Instant;");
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
        Declared declared = isoDate(field);
        for (final AnnotationNode each : annotations(field)) {
            final Optional<String> name = ConstraintLimits.nameOf(each);
            if (name.isPresent()) {
                declared = declared.and(new Declared(ConstraintLimits.isRequired(name.get()),
                        ConstraintLimits.of(name.get(), each, TEXT.equals(field.desc)), Collections.emptyList()));
            }
        }
        return declared;
    }

    // A date Jackson reads only as ISO writes it, having no @JsonFormat to give it another pattern: the document's
    // "format" for such a date or time
    private static Declared isoDate(final FieldNode field) {
        final boolean iso = ISO_DATES.contains(field.desc)
                && annotations(field).stream().noneMatch(each -> FORMATTED.equals(each.desc));
        final String format = ISO_DATES.get(0).equals(field.desc) ? "date" : "date-time";
        return iso ? new Declared(false, Collections.singletonMap("format", format), Collections.emptyList())
                : Declared.none();
    }

    private static List<AnnotationNode> annotations(final FieldNode field) {
        return field.visibleAnnotations == null ? Collections.emptyList() : field.visibleAnnotations;
    }
}
