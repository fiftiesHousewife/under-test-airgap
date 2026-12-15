package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import io.github.fiftieshousewife.airgap.localstart.explore.referencedata.EnumConstants;
import io.github.fiftieshousewife.airgap.localstart.explore.referencedata.LookupsAlong;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.objectweb.asm.tree.MethodNode;

/**
 * The values an application's code takes for a value it reads by a name, read from its class files without loading
 * them: the constants of each enum it turns the value into (see EnumReads), the values a method the failure passed
 * looks it up among in an enum's constants (see LookupsAlong) or takes a constant at its place by, else the texts the
 * method a failure was thrown in compares it with (see TextComparisons). The classes nearest a failure are read
 * first: those in the package of the class it was thrown in, then in the package above it, if that has three parts or
 * more. So of two enums one name is read into, the one beside the failing code is taken, and a failure in a shared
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
     * @param callers the frames outside it, innermost first, the first that calls its method naming a value the
     *     method compares and was passed, as one past a framework's proxies does
     * @param names the names to look for, each the last part of a field's path
     * @return each of them the code nearest the frame turns into an enum, with the enum's constants in order, or the
     *     frame's method compares with texts, with the texts, a parameter by the name its caller read the value by
     */
    public Map<String, List<String>> near(final ThrownAt at, final List<ThrownAt> callers,
            final Collection<String> names) {
        final Map<String, List<String>> found = new LinkedHashMap<>();
        places(at.getClassName()).forEach(place -> readsUnder(place).forEach((name, type) -> {
            if (names.contains(name) && !found.containsKey(name)) {
                EnumConstants.names(classes, type).ifPresent(values -> found.put(name, values));
            }
        }));
        named(found, names, new LookupsAlong(classes, this::passedBy).of(at, callers));
        named(found, names, placesRead(at, callers));
        named(found, names, compared(at, callers, true));
        return found;
    }

    // The places among an enum's constants a method the frames passed through takes a constant at by each name
    private Map<String, List<String>> placesRead(final ThrownAt at, final List<ThrownAt> callers) {
        final Map<String, List<String>> read = new LinkedHashMap<>();
        Stream.concat(Stream.of(at), callers.stream()).flatMap(frame -> classes.methodsAt(frame).stream())
                .forEach(each -> EnumReads.byPlace(each.getKey().name, each.getValue()).forEach((name, type) ->
                        EnumConstants.places(classes, type).ifPresent(places -> read.putIfAbsent(name, places))));
        return read;
    }

    private static void named(final Map<String, List<String>> found, final Collection<String> names,
            final Map<String, List<String>> more) {
        more.forEach((name, values) -> {
            if (names.contains(name)) {
                found.putIfAbsent(name, values);
            }
        });
    }

    // The texts the method thrown in compares each name with (see TextComparisons): only that method, as a package
    // compares a common name such as command with many other values; a parameter by the name its caller passed it by
    private Map<String, List<String>> compared(final ThrownAt at, final List<ThrownAt> callers,
            final boolean texts) {
        final Map<String, List<String>> compared = new LinkedHashMap<>();
        classes.methodsAt(at).forEach(each -> {
            TextComparisons.in(each.getKey(), each.getValue(), texts).forEach(compared::putIfAbsent);
            TextComparisons.byParameter(each.getKey(), each.getValue(), texts).forEach((parameter, found) -> passedBy(
                    callers, each.getValue(), parameter).ifPresent(name -> compared.putIfAbsent(name, found)));
        });
        return compared;
    }

    private Optional<String> passedBy(final List<ThrownAt> callers, final MethodNode called, final int parameter) {
        return callers.stream().flatMap(caller -> classes.methodsAt(caller).stream())
                .map(each -> TextComparisons.passedTo(each.getKey(), new ValueSources(each.getKey().name,
                        each.getValue(), new Called(classes, 0)), called).get(parameter))
                .filter(Objects::nonNull).findFirst();
    }

    /**
     * @param at the frame a failure was thrown at
     * @param callers the frames outside it, innermost first
     * @param names the names to look for
     * @return those the method thrown in compares with a value that isn't a constant, as a code it made and holds
     */
    public Set<String> comparedWithValues(final ThrownAt at, final List<ThrownAt> callers,
            final Collection<String> names) {
        return compared(at, callers, false).keySet().stream().filter(names::contains)
                .collect(Collectors.toCollection(LinkedHashSet::new));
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

    private static String packageOf(final String name) {
        return name.substring(0, Math.max(0, name.lastIndexOf('.')));
    }
}
