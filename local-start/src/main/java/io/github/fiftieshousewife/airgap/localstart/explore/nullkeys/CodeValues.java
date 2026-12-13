package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

/**
 * The values an application's code takes for a value it reads by a name, read from its class files without loading
 * them: the constants of each enum it turns the value into (see EnumReads), else the texts the method a failure was
 * thrown in compares it with (see TextComparisons). The classes nearest a failure are read
 * first: those in the package of the class it was thrown in, then in the package above it, if that has three parts
 * or more. So of two enums one name is read into, the one beside the failing code is taken, and a failure in a shared
 * helper doesn't read the whole application.
 */
public final class CodeValues {

    private static final int FEWEST_PARTS = 3;
    private static final int LEVELS = 2;

    private final ClassPathFiles files;
    private final ClassFiles classes;
    private final Map<String, Map<String, String>> readsByClass = new HashMap<>();

    /** @param files the class files of the application's class path */
    public CodeValues(final ClassPathFiles files) {
        this.files = files;
        this.classes = new ClassFiles(files);
    }

    /**
     * @param at the frame a failure was thrown at
     * @param names the names to look for, each the last part of a field's path
     * @return each of them the code nearest the frame turns into an enum, with the enum's constants in order, or the
     *     frame's method compares with texts, with the texts
     */
    public Map<String, List<String>> near(final ThrownAt at, final Collection<String> names) {
        final Map<String, List<String>> found = new LinkedHashMap<>();
        places(at.getClassName()).forEach(place -> readsUnder(place).forEach((name, type) -> {
            if (names.contains(name) && !found.containsKey(name)) {
                constants(type).ifPresent(values -> found.put(name, values));
            }
        }));
        compared(at).forEach((name, texts) -> {
            if (names.contains(name)) {
                found.putIfAbsent(name, texts);
            }
        });
        return found;
    }

    // The texts the method thrown in compares each name with (see TextComparisons): only that method, as a package
    // compares a common name such as command with many other values
    private Map<String, List<String>> compared(final ThrownAt at) {
        final Map<String, List<String>> compared = new LinkedHashMap<>();
        classes.node(at.getClassName().replace('.', '/') + ".class").ifPresent(node -> node.methods.stream()
                .filter(method -> method.name.equals(at.getMethod()))
                .forEach(method -> TextComparisons.in(node.name, method).forEach(compared::putIfAbsent)));
        return compared;
    }

    // The packages read for a class a failure was thrown in, nearest first: its own, then the one above it, each
    // only if it has three parts or more
    static List<String> places(final String className) {
        final List<String> places = new ArrayList<>();
        String place = packageOf(className);
        while (places.size() < LEVELS && place.split("\\.").length >= FEWEST_PARTS) {
            places.add(place);
            place = packageOf(place);
        }
        return places;
    }

    private Map<String, String> readsUnder(final String place) {
        final Map<String, String> reads = new LinkedHashMap<>();
        files.classesUnder(place.replace('.', '/')).forEach(path -> readsByClass.computeIfAbsent(path, this::readsIn)
                .forEach(reads::putIfAbsent));
        return reads;
    }

    private Map<String, String> readsIn(final String path) {
        final Map<String, String> reads = new LinkedHashMap<>();
        classes.node(path).ifPresent(node -> node.methods.forEach(method -> EnumReads.in(node.name, method)
                .forEach(reads::putIfAbsent)));
        return reads;
    }

    // The enum's constants in the order it declares them; empty if the class isn't an enum on the class path
    private Optional<List<String>> constants(final String type) {
        return classes.named(type).filter(CodeValues::isEnum).map(node -> node.fields.stream()
                .filter(field -> (field.access & Opcodes.ACC_ENUM) != 0).map(field -> field.name)
                .collect(Collectors.toList())).filter(values -> !values.isEmpty());
    }

    private static boolean isEnum(final ClassNode node) {
        return (node.access & Opcodes.ACC_ENUM) != 0;
    }

    private static String packageOf(final String name) {
        return name.substring(0, Math.max(0, name.lastIndexOf('.')));
    }
}
