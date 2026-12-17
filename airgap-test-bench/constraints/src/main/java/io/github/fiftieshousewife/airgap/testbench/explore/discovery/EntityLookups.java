package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.Columns;
import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origin;
import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origins;
import java.util.AbstractMap;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * The tables a method looks rows up in by fields of the body. A field's value passed as the id to a Spring Data
 * repository's lookup by id of one argument, such as {@code findById}, refers to the table the repository's entity is
 * kept in; so does one passed to a method that passes the parameter itself on so, as a repository wrapper's {@code
 * findOneWithNotFoundDetection(id)} does, up to three calls deep. A repository is an interface whose generic
 * supertype's first type argument is an entity with a JPA Table annotation. What each method passes on is read once for
 * each depth it is met at, since one read deeper is cut short by the depth.
 */
public final class EntityLookups {

    private static final Set<String> BY_ID = Collections.unmodifiableSet(new HashSet<>(Arrays.asList("findById",
            "existsById", "getById", "getOne", "getReferenceById")));
    private static final Pattern TYPE_ARGUMENT = Pattern.compile("<L([^;<>]++);");
    private static final int MOST_DEPTH = 3;
    private final ClassFiles classes;
    private final Callees callees;
    private final Map<String, Map<Integer, String>> passedOn = new HashMap<>();

    /** @param classes the application's class files */
    public EntityLookups(final ClassFiles classes) {
        this.classes = classes;
        this.callees = new Callees(classes);
    }

    /**
     * @param owner the internal name of the method's class
     * @param method the method, with its code
     * @return each body field's path the method looks a row up by, with the table the row is in and the column its id
     *     is kept in, as {@code table.column}
     */
    public Map<String, String> of(final String owner, final MethodNode method) {
        final Map<String, String> tables = new LinkedHashMap<>();
        lookedUp(owner, method, 0).forEach(each -> {
            if (!each.getKey().getPath().isEmpty()) {
                tables.putIfAbsent(each.getKey().getPath(), each.getValue());
            }
        });
        return tables;
    }

    // Each value a method passes as an id to a lookup, with the lookup's table
    private List<Map.Entry<Origin, String>> lookedUp(final String owner, final MethodNode method, final int depth) {
        final Origins origins = Origins.gettersOnTheBody(owner, method);
        return StreamSupport.stream(method.instructions.spliterator(), false)
                .filter(MethodInsnNode.class::isInstance)
                .flatMap(at -> CallSite.of(at)
                        .map(site -> placesLookedUp((MethodInsnNode) at, depth).entrySet().stream()
                                .flatMap(place -> site.argument(origins, place.getKey())
                                        .map(value -> new AbstractMap.SimpleImmutableEntry<>(value, place.getValue()))
                                        .map(Stream::of)
                                        .orElseGet(Stream::empty)))
                        .orElseGet(Stream::empty))
                .collect(Collectors.toList());
    }

    // The arguments a call looks rows up by, by place, with their tables
    private Map<Integer, String> placesLookedUp(final MethodInsnNode call, final int depth) {
        if (BY_ID.contains(call.name) && Type.getArgumentTypes(call.desc).length == 1) {
            return entityTable(call.owner).map(table -> Collections.singletonMap(0, table))
                    .orElseGet(Collections::emptyMap);
        }
        return depth < MOST_DEPTH ? callees.of(call).map(callee -> parametersLookedUp(callee, depth + 1))
                .orElseGet(Collections::emptyMap) : Collections.emptyMap();
    }

    private Map<Integer, String> parametersLookedUp(final Map.Entry<String, MethodNode> callee, final int depth) {
        final String key = String.format(Locale.ROOT, "%s.%s%s %d", callee.getKey(), callee.getValue().name,
                callee.getValue().desc, depth);
        final Map<Integer, String> known = passedOn.get(key);
        if (known != null) {
            return known;
        }
        passedOn.put(key, Collections.emptyMap());
        final Map<Integer, String> places = new HashMap<>();
        lookedUp(callee.getKey(), callee.getValue(), depth).stream()
                .filter(each -> each.getKey().getParameter() >= 0 && each.getKey().getPath().isEmpty())
                .forEach(each -> places.putIfAbsent(each.getKey().getParameter(), each.getValue()));
        passedOn.put(key, places);
        return places;
    }

    // The table of the entity a repository's generic supertype names first, if it is kept in one
    private Optional<String> entityTable(final String repository) {
        return classes.named(repository).map(node -> node.signature).map(TYPE_ARGUMENT::matcher)
                .flatMap(this::firstTable);
    }

    private Optional<String> firstTable(final Matcher arguments) {
        while (arguments.find()) {
            final Optional<String> table = classes.named(arguments.group(1)).flatMap(this::keyColumn);
            if (table.isPresent()) {
                return table;
            }
        }
        return Optional.empty();
    }

    // The entity's table and the column its id is kept in, as table.column
    private Optional<String> keyColumn(final ClassNode entity) {
        return Optional.ofNullable(Columns.table(entity)).flatMap(table -> EntityIds.column(classes, entity)
                .map(column -> String.format(Locale.ROOT, "%s.%s", table, column)));
    }
}
