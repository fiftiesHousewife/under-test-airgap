package io.github.fiftieshousewife.airgap.localstart.explore.declared;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The constraints Bean Validation declares on a request body's properties, and the dates a body reads only in one form,
 * read from the class files without loading them. Where the document names the body's schema after a class nested in
 * another, written only to describe it, the body's class is the one the JAX-RS resource method beside it reads the
 * body into (see ResourceBodies). Otherwise the body's class is found by its simple name, which a document made from
 * the code gives the body's schema: of the classes with that name, the one whose properties hold most of the fields
 * the document lists, and none unless it holds half of them or more, so a class of the same name elsewhere is passed
 * by.
 */
public final class BodyConstraints {

    private final ClassPathFiles files;
    private final ClassFiles classFiles;
    private final BodyProperties properties;
    private final ResourceBodies resources;
    private Set<String> everyClass;

    /** @param files the class files of the application's class path */
    public BodyConstraints(final ClassPathFiles files) {
        this.files = files;
        this.classFiles = new ClassFiles(files);
        this.properties = new BodyProperties(classFiles);
        this.resources = new ResourceBodies(files, classFiles);
    }

    /**
     * @param operation a create, whose body's type and fields the document lists
     * @return each of its body's fields the body's class declares a constraint on, with what it declares
     */
    public Map<String, Declared> of(final Operation operation) {
        final Collection<String> fields = operation.fields().keySet();
        return described(operation.getBodyType()).stream()
                .map(path -> path.substring(0, Math.max(0, path.lastIndexOf('/')))).distinct()
                .map(place -> resources.of(place, operation.getMethod(), operation.getUrl().getPath()))
                .filter(Optional::isPresent).map(found -> properties.of(found.get()))
                .filter(found -> held(found, fields) * 2 >= fields.size()).findFirst()
                .map(BodyConstraints::constrained).orElseGet(() -> of(operation.getBodyType(), fields));
    }

    // The class files of each class of the schema's name nested in another, as a class written to describe a
    // resource's bodies holds one for each
    private List<String> described(final String simpleName) {
        return simpleName.isEmpty() ? Collections.emptyList() : classPath().stream()
                .filter(path -> path.endsWith("$" + simpleName + ".class")).collect(Collectors.toList());
    }

    /**
     * @param simpleName the name of the body's schema, such as {@code PostLoansRequest}; empty if it has none
     * @param fields the fields the document lists for the body
     * @return each field the class declares a constraint on, with what it declares
     */
    public Map<String, Declared> of(final String simpleName, final Collection<String> fields) {
        if (simpleName.isEmpty() || fields.isEmpty()) {
            return Collections.emptyMap();
        }
        final String file = "/" + simpleName + ".class";
        return classPath().stream().filter(path -> path.endsWith(file) || path.equals(file.substring(1)))
                .map(classFiles::node).filter(Optional::isPresent).map(found -> properties.of(found.get()))
                .max(Comparator.comparingLong(found -> held(found, fields)))
                .filter(found -> held(found, fields) * 2 >= fields.size()).map(BodyConstraints::constrained)
                .orElse(Collections.emptyMap());
    }

    private Set<String> classPath() {
        if (everyClass == null) {
            everyClass = files.classesUnder("");
        }
        return everyClass;
    }

    private static long held(final Map<String, Declared> found, final Collection<String> fields) {
        return fields.stream().filter(found::containsKey).count();
    }

    private static Map<String, Declared> constrained(final Map<String, Declared> found) {
        return found.entrySet().stream().filter(each -> !each.getValue().isEmpty()).collect(Collectors.toMap(
                Map.Entry::getKey, Map.Entry::getValue, (one, ignored) -> one, LinkedHashMap::new));
    }
}
