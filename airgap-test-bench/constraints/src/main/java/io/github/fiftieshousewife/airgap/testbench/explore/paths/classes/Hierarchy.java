package io.github.fiftieshousewife.airgap.testbench.explore.paths.classes;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Made;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;

/**
 * The application's classes as a hierarchy, by internal name: each class's superclass, and the classes that extend
 * or implement each class or interface directly.
 */
public final class Hierarchy {

    private final Map<String, String> superclasses = new HashMap<>();
    private final Map<String, List<String>> subtypes = new HashMap<>();
    private final Map<String, Set<String>> annotationTexts = new HashMap<>();
    private final Set<String> errorTypes = new HashSet<>();
    private final Map<String, String> mapperCodes = new HashMap<>();
    private final Map<String, String> mapperStatuses = new HashMap<>();

    private Hierarchy() {
    }

    /**
     * @param classes the application's classes
     * @param names the internal names of the classes to place, such as every class under the application's packages
     * @return their hierarchy
     */
    public static Hierarchy of(final ClassFiles classes, final Collection<String> names) {
        final Hierarchy hierarchy = new Hierarchy();
        final List<ClassNode> placed = new ArrayList<>();
        names.forEach(name -> classes.named(name).ifPresent(placed::add));
        placed.forEach(hierarchy::place);
        hierarchy.mapperStatuses.putAll(MapperStatuses.of(placed));
        hierarchy.errorTypes.addAll(ErrorTypes.of(placed, type -> hierarchy.superclassOf(type)
                .orElseGet(() -> JdkTypes.superclassOf(type)), hierarchy::isClientError));
        hierarchy.mapperCodes.putAll(MapperCodes.of(placed));
        return hierarchy;
    }

    /**
     * @param type a class's internal name
     * @return its superclass, if the class was placed
     */
    public Optional<String> superclassOf(final String type) {
        return Optional.ofNullable(superclasses.get(type));
    }

    /**
     * @param type a class's or an interface's internal name
     * @return the placed classes and interfaces that extend or implement it directly
     */
    public List<String> subtypesOf(final String type) {
        return Collections.unmodifiableList(subtypes.getOrDefault(type, Collections.emptyList()));
    }

    /**
     * @param type a class's internal name
     * @return the text values of the annotations on the class, such as the entity and action a command handler's
     *     annotation selects it by
     */
    public Set<String> annotationTextsOf(final String type) {
        return Collections.unmodifiableSet(annotationTexts.getOrDefault(type, Collections.emptySet()));
    }

    /**
     * @return the application's error types: the items of a list an exception of the application's is made with,
     *     each made where a validator reports an error it collects
     */
    public Set<String> getErrorTypes() {
        return Collections.unmodifiableSet(errorTypes);
    }

    /**
     * @param site an error site
     * @return the site, with the code the exception mapper for its exception holds if it has no code of its own
     */
    public Site coded(final Site site) {
        if (!"*".equals(site.code()) || !(site.getFailure() instanceof Made)) {
            return site;
        }
        return mapperCodeOf(((Made) site.getFailure()).getType())
                .map(code -> site.toBuilder().arguments(Collections.singletonList(new Constant(code))).build())
                .orElse(site);
    }

    /**
     * @param site a throw, or an exception a method returns for another to throw
     * @return whether a request failing there is the application turning it down: the application's exception
     *     mappers respond to its exception, or a supertype, with a 4xx. Where no mapper's status is read, as in an
     *     application these classes don't read the mappers of, every one is
     */
    public boolean isClientError(final Site site) {
        return mapperStatuses.isEmpty()
                || site.getFailure() instanceof Made && isClientError(((Made) site.getFailure()).getType());
    }

    // Whether the nearest of the type and its superclasses a mapper responds to is answered with a 4xx; every type
    // is where no mapper's status is read
    private boolean isClientError(final String exception) {
        if (mapperStatuses.isEmpty()) {
            return true;
        }
        for (String type = exception; type != null; type = superclassOf(type).orElse(null)) {
            if (mapperStatuses.containsKey(type)) {
                return MapperStatuses.isClientError(mapperStatuses.get(type));
            }
        }
        return false;
    }

    private Optional<String> mapperCodeOf(final String exception) {
        for (String type = exception; type != null; type = superclassOf(type).orElse(null)) {
            if (mapperCodes.containsKey(type)) {
                return Optional.of(mapperCodes.get(type));
            }
        }
        return Optional.empty();
    }

    private void place(final ClassNode node) {
        final Set<String> texts = AnnotationTexts.of(node);
        if (!texts.isEmpty()) {
            annotationTexts.put(node.name, texts);
        }
        if (node.superName != null) {
            superclasses.put(node.name, node.superName);
            subtypes.computeIfAbsent(node.superName, ignored -> new ArrayList<>()).add(node.name);
        }
        node.interfaces.forEach(each -> subtypes.computeIfAbsent(each, ignored -> new ArrayList<>()).add(node.name));
    }
}
