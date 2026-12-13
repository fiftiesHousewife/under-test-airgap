package io.github.fiftieshousewife.airgap.localstart.explore.declared;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The constraints Bean Validation declares on a request body's properties, read from the class files without
 * loading them. The body's class is found by its simple name, which a document made from the code gives the body's
 * schema: of the classes with that name, the one whose properties hold most of the fields the document lists, and
 * none unless it holds half of them or more, so a class of the same name elsewhere is passed by.
 */
public final class BodyConstraints {

    private final ClassPathFiles files;
    private final ClassFiles classFiles;
    private final BodyProperties properties;
    private Set<String> everyClass;

    /** @param files the class files of the application's class path */
    public BodyConstraints(final ClassPathFiles files) {
        this.files = files;
        this.classFiles = new ClassFiles(files);
        this.properties = new BodyProperties(classFiles);
    }

    /**
     * @param operation a create, whose body's type and fields the document lists
     * @return each of its body's fields the body's class declares a constraint on, with what it declares
     */
    public Map<String, Declared> of(final Operation operation) {
        return of(operation.getBodyType(), operation.fields().keySet());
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
