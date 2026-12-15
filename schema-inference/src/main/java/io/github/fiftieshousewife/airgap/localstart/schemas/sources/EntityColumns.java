package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import io.github.fiftieshousewife.airgap.localstart.classfile.ClassFile;
import io.github.fiftieshousewife.airgap.localstart.classfile.JavaField;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

// Names follow Spring Boot's default: a name the annotation leaves out is the field's or class's in snake case, and a
// many-to-one's column is the field's with _id, typed as the other entity's id. A superclass's columns come first.
// Static and transient fields, @Transient, and collections are no columns.
final class EntityColumns {

    private static final int STATIC_OR_TRANSIENT = 0x0008 | 0x0080;
    private static final List<String> NOT_COLUMNS = Arrays.asList("Transient", "OneToMany", "ManyToMany",
            "ElementCollection", "Embedded", "EmbeddedId");
    private static final Pattern WORD_START = Pattern.compile("([a-z0-9])([A-Z])");
    private static final Map<String, String> PRIMITIVES = new HashMap<>();

    static {
        PRIMITIVES.put("I", "java.lang.Integer");
        PRIMITIVES.put("J", "java.lang.Long");
        PRIMITIVES.put("S", "java.lang.Short");
        PRIMITIVES.put("B", "java.lang.Byte");
        PRIMITIVES.put("Z", "java.lang.Boolean");
        PRIMITIVES.put("D", "java.lang.Double");
        PRIMITIVES.put("F", "java.lang.Float");
    }

    private final ClassFile entity;
    private final Map<String, ClassFile> classes;

    EntityColumns(final ClassFile entity, final Map<String, ClassFile> classes) {
        this.entity = entity;
        this.classes = classes;
    }

    MappedTable table() {
        final Map<String, Object> table = JpaEntities.annotation(entity.getAnnotations(), "Table");
        final String simple = entity.getName().substring(Math.max(entity.getName().lastIndexOf('/'),
                entity.getName().lastIndexOf('$')) + 1);
        final Object named = table == null ? null : table.get("name");
        final String name = named instanceof String ? (String) named : snake(simple);
        final List<ClassFile> topFirst = new ArrayList<>();
        for (ClassFile type = entity; type != null; type = classes.get(type.getSuperName())) {
            topFirst.add(0, type);
        }
        final List<MappedColumn> columns = new ArrayList<>();
        topFirst.forEach(type -> type.getFields().stream().filter(EntityColumns::isColumn)
                .forEach(field -> columns.add(columnOf(field))));
        return new MappedTable(name.toLowerCase(Locale.ROOT), "its JPA entity, " + entity.getName().replace('/', '.'),
                columns);
    }

    private static boolean isColumn(final JavaField field) {
        return (field.getAccess() & STATIC_OR_TRANSIENT) == 0
                && NOT_COLUMNS.stream().noneMatch(not -> JpaEntities.annotated(field.getAnnotations(), not));
    }

    private MappedColumn columnOf(final JavaField field) {
        final Map<String, Map<String, Object>> annotations = field.getAnnotations();
        final boolean joined = isJoin(annotations);
        return MappedColumn.builder().name(nameOf(field, joined))
                .javaType(joined ? idTypeOf(field.getDescriptor()) : typeOf(field.getDescriptor()))
                .key(JpaEntities.annotated(annotations, "Id")).identity(isIdentity(annotations)).build();
    }

    private static boolean isJoin(final Map<String, Map<String, Object>> annotations) {
        return JpaEntities.annotated(annotations, "ManyToOne") || JpaEntities.annotated(annotations, "OneToOne");
    }

    private static String nameOf(final JavaField field, final boolean joined) {
        final Map<String, Object> named = JpaEntities.annotation(field.getAnnotations(),
                joined ? "JoinColumn" : "Column");
        final Object given = named == null ? null : named.get("name");
        return (given instanceof String ? (String) given : snake(field.getName()) + (joined ? "_id" : ""))
                .toLowerCase(Locale.ROOT);
    }

    private static boolean isIdentity(final Map<String, Map<String, Object>> annotations) {
        final Map<String, Object> generated = JpaEntities.annotation(annotations, "GeneratedValue");
        return generated != null && "IDENTITY".equals(generated.get("strategy"));
    }

    private String idTypeOf(final String descriptor) {
        for (ClassFile type = classes.get(className(descriptor)); type != null;
                type = classes.get(type.getSuperName())) {
            final String id = type.getFields().stream().filter(field -> JpaEntities.annotated(field.getAnnotations(),
                    "Id")).map(field -> typeOf(field.getDescriptor())).findFirst().orElse(null);
            if (id != null) {
                return id;
            }
        }
        return null;
    }

    private static String typeOf(final String descriptor) {
        return PRIMITIVES.getOrDefault(descriptor, descriptor.startsWith("L") ? className(descriptor).replace('/', '.')
                : null);
    }

    private static String className(final String descriptor) {
        return descriptor.startsWith("L") ? descriptor.substring(1, descriptor.length() - 1) : descriptor;
    }

    static String snake(final String name) {
        return WORD_START.matcher(name).replaceAll("$1_$2").toLowerCase(Locale.ROOT);
    }
}
