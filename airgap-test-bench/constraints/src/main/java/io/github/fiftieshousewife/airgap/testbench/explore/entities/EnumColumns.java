package io.github.fiftieshousewife.airgap.testbench.explore.entities;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.ColumnValues;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.objectweb.asm.tree.ClassNode;

/**
 * The value each column that holds an enum field of one of the application's entities needs, read from its class
 * files: the name of one of the enum's constants for a field kept by name, or a position for one kept by position. A
 * filler such as a word is no value of the enum, and the application fails to read the row back. The class path is
 * read once, at the first question.
 */
public final class EnumColumns implements ColumnValues {

    private final List<File> places;
    private final ClassFiles classes;
    private final EntityFields fields;
    private Map<String, String> values;

    /** @param places the application's class path, its folders and jars in order */
    public EnumColumns(final List<File> places) {
        this.places = new ArrayList<>(places);
        this.classes = new ClassFiles(new ClassPathFiles(this.places));
        this.fields = new EntityFields(classes);
    }

    @Override
    public Optional<String> valueFor(final String table, final String column) {
        if (values == null) {
            values = read();
        }
        return Optional.ofNullable(values.get(key(table, column)));
    }

    private Map<String, String> read() {
        final Map<String, String> read = new HashMap<>();
        for (final String path : TableClasses.on(places)) {
            classes.node(path).ifPresent(entity -> add(entity, read));
        }
        return read;
    }

    private void add(final ClassNode entity, final Map<String, String> read) {
        tableName(entity).ifPresent(table -> fields.each(entity, (column, field) -> EnumValue.of(field, classes)
                .ifPresent(value -> read.putIfAbsent(key(table, column), value))));
    }

    private static Optional<String> tableName(final ClassNode entity) {
        return Annotated.find(entity.visibleAnnotations, "Table")
                .flatMap(table -> Annotated.value(table, "name"))
                .map(String::valueOf);
    }

    private static String key(final String table, final String column) {
        return table.toLowerCase(Locale.ROOT) + "." + column.toLowerCase(Locale.ROOT);
    }
}
