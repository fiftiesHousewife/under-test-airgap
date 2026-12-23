package io.github.fiftieshousewife.airgap.testbench.explore.declared;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

// The class a JAX-RS resource method reads its request body into: the method of a class in the package given whose
// paths, the class's and its own, end the operation's path, and whose HTTP method is the operation's; its body is the
// first parameter no JAX-RS annotation binds to the request's path, query, headers or form, if it is a class of the
// application's. A document made from the code may give the body's schema a class written only to describe it, beside
// the resource; the class the body is read into is the one whose declarations hold
final class ResourceBodies {

    private final ClassPathFiles files;
    private final ClassFiles classes;

    ResourceBodies(final ClassPathFiles files, final ClassFiles classes) {
        this.files = files;
        this.classes = classes;
    }

    // The body's class of the resource method in the package that serves the HTTP method and path, if one reads one
    Optional<ClassNode> of(final String packagePath, final String method, final String path) {
        return files.classesUnder(packagePath).stream().map(classes::node).filter(Optional::isPresent)
                .map(Optional::get).flatMap(resource -> ResourceMethods.serving(resource, method, path))
                .map(ResourceBodies::bodyType).filter(Optional::isPresent).map(Optional::get).findFirst()
                .flatMap(classes::named);
    }

    private static Optional<String> bodyType(final MethodNode method) {
        final Type[] parameters = Type.getArgumentTypes(method.desc);
        return IntStream.range(0, parameters.length).filter(at -> takesTheBody(method, at))
                .mapToObj(at -> parameters[at]).findFirst().filter(type -> type.getSort() == Type.OBJECT)
                .map(Type::getInternalName).filter(name -> !name.startsWith("java/"));
    }

    // Whether no JAX-RS annotation binds the parameter at the place to a part of the request other than its body
    private static boolean takesTheBody(final MethodNode method, final int at) {
        final List<AnnotationNode> on = method.visibleParameterAnnotations == null
                || method.visibleParameterAnnotations[at] == null ? Collections.emptyList()
                : method.visibleParameterAnnotations[at];
        return on.stream().noneMatch(each -> ResourceMethods.PACKAGES.stream().anyMatch(each.desc::startsWith));
    }
}
