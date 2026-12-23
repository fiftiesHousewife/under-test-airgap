package io.github.fiftieshousewife.airgap.testbench.explore.declared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

class ResourceMethodsTest {

    @Test
    @DisplayName("A resource's paths serve a route they end at a slash, and paths that join to nothing serve none")
    void servesARouteItsPathsEndAtASlash() {
        assertAll(
                () -> assertThat(ResourceMethods.serving(resource("charges"), "POST", "/api/loans/{id}/charges"))
                        .hasSize(1),
                () -> assertThat(ResourceMethods.serving(resource("charges"), "POST", "/api/loans/extracharges"))
                        .isEmpty(),
                () -> assertThat(ResourceMethods.serving(resource("/"), "POST", "/api/loans")).isEmpty());
    }

    private static ClassNode resource(final String path) {
        final ClassNode c = new ClassNode();
        c.name = "a/Resource";
        c.visibleAnnotations = Collections.singletonList(annotation("Ljakarta/ws/rs/Path;", path));
        final MethodNode create = new MethodNode(Opcodes.ACC_PUBLIC, "create", "()V", null, null);
        create.visibleAnnotations = Collections.singletonList(new AnnotationNode("Ljakarta/ws/rs/POST;"));
        c.methods = new ArrayList<>(Collections.singletonList(create));
        return c;
    }

    private static AnnotationNode annotation(final String desc, final String value) {
        final AnnotationNode a = new AnnotationNode(desc);
        final List<Object> values = new ArrayList<>();
        values.add("value");
        values.add(value);
        a.values = values;
        return a;
    }
}
