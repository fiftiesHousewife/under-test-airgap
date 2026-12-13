package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.MethodNode;

// The name a request gives a method's parameter, from the annotation that binds it, such as JAX-RS's
// @QueryParam("officeId") or Spring's @RequestParam(name = "officeId"), as the framework calls the method itself
final class ParameterNames {

    private static final List<String> BINDINGS = Arrays.asList("/QueryParam;", "/PathParam;", "/FormParam;",
            "/FormDataParam;", "/HeaderParam;", "/RequestParam;", "/PathVariable;", "/RequestHeader;");
    private static final List<String> NAMING = Arrays.asList("value", "name");

    private ParameterNames() {
    }

    static Optional<String> of(final MethodNode method, final int parameter) {
        final List<AnnotationNode>[] annotations = method.visibleParameterAnnotations;
        if (annotations == null || parameter >= annotations.length || annotations[parameter] == null) {
            return Optional.empty();
        }
        return annotations[parameter].stream().filter(ParameterNames::binds).map(ParameterNames::named)
                .filter(Optional::isPresent).map(Optional::get).findFirst();
    }

    private static boolean binds(final AnnotationNode annotation) {
        return BINDINGS.stream().anyMatch(annotation.desc::endsWith);
    }

    // The annotation's value or name, as its values list each name then its value
    private static Optional<String> named(final AnnotationNode annotation) {
        final List<Object> values = annotation.values == null ? Arrays.asList() : annotation.values;
        for (int at = 0; at + 1 < values.size(); at += 2) {
            if (NAMING.contains(values.get(at)) && isText(values.get(at + 1))) {
                return Optional.of((String) values.get(at + 1));
            }
        }
        return Optional.empty();
    }

    private static boolean isText(final Object value) {
        return value instanceof String && !((String) value).isEmpty();
    }
}
