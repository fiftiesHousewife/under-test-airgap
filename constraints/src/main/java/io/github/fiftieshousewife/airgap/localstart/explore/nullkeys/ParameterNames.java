package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.StreamSupport;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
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

    // The name the parameter is bound by, else the one a method of the class binds the parameter of its own it passes
    // on in that place, through any number of the class's methods, as a public method passes a request's values on
    // to private ones
    static Optional<String> boundOrPassedOn(final ClassNode owner, final MethodNode method, final int parameter) {
        return new PassedOn(owner).nameOf(method, parameter);
    }

    private static boolean binds(final AnnotationNode annotation) {
        return BINDINGS.stream().anyMatch(annotation.desc::endsWith);
    }

    // The annotation's value or name, as its values list each name then its value
    static Optional<String> named(final AnnotationNode annotation) {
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

    // The callers followed from one parameter, each method once
    private static final class PassedOn {

        private final ClassNode owner;
        private final Set<MethodNode> seen = new HashSet<>();

        PassedOn(final ClassNode owner) {
            this.owner = owner;
        }

        Optional<String> nameOf(final MethodNode method, final int parameter) {
            final Optional<String> bound = of(method, parameter);
            if (bound.isPresent() || !seen.add(method)) {
                return bound;
            }
            final String called = owner.name + "." + method.name + method.desc;
            final int fromTop = Type.getArgumentTypes(method.desc).length - parameter;
            return owner.methods.stream().filter(caller -> !seen.contains(caller))
                    .map(caller -> passedOn(new ValueSources(owner.name, caller), called, fromTop))
                    .filter(Optional::isPresent).map(Optional::get).findFirst();
        }

        // The name the caller binds the parameter it passes to the call, the argument this far from the stack's top
        private Optional<String> passedOn(final ValueSources sources, final String called, final int fromTop) {
            return StreamSupport.stream(sources.node().instructions.spliterator(), false)
                    .filter(MethodInsnNode.class::isInstance).map(MethodInsnNode.class::cast)
                    .filter(call -> called.equals(call.owner + "." + call.name + call.desc))
                    .map(sources::frameOf).filter(Objects::nonNull)
                    .map(frame -> frame.getStack(frame.getStackSize() - fromTop))
                    .map(value -> Parameters.of(sources, value).flatMap(passed -> nameOf(sources.node(), passed)))
                    .filter(Optional::isPresent).map(Optional::get).findFirst();
        }
    }
}
