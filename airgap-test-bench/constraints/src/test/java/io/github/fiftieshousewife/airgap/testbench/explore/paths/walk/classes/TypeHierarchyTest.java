package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

final class TypeHierarchyTest {

    private final TypeHierarchy types = new TypeHierarchy(index(
            "app/Invalid", "java/lang/IllegalArgumentException",
            "app/Refused", "lib/DataException",
            "app/Plain", "java/lang/Object"), Libraries.NONE);

    @Test
    void anApplicationsExceptionIsReadUpThroughTheJdksClasses() {
        assertAll(
                () -> assertThat(types.ancestors("app/Invalid")).containsExactly("app/Invalid",
                        "java/lang/IllegalArgumentException", "java/lang/RuntimeException", "java/lang/Exception",
                        "java/lang/Throwable", "java/lang/Object"),
                () -> assertThat(types.isUnchecked("app/Invalid")).isTrue(),
                () -> assertThat(types.isThrowable("app/Invalid")).isTrue(),
                () -> assertThat(types.isA("java/io/FileNotFoundException", "java/io/IOException")).isTrue(),
                () -> assertThat(types.isUnchecked("java/io/IOException")).isFalse());
    }

    @Test
    void aChainEndingAtAClassThatCantBeReadIsThrowableOnlyByThatClassesName() {
        assertAll(
                () -> assertThat(types.ancestors("app/Refused")).containsExactly("app/Refused", "lib/DataException"),
                () -> assertThat(types.isThrowable("app/Refused")).isTrue(),
                () -> assertThat(types.isUnchecked("app/Refused")).isFalse(),
                () -> assertThat(types.isThrowable("app/Plain")).isFalse());
    }

    @Test
    @DisplayName("A class is read from the libraries given and the JDK's, never from the rest of the JVM's class path")
    void readsOnlyTheLibrariesGivenAndTheJdks() {
        final String onTheTestsClassPath = Type.getInternalName(Assertions.class);
        assertAll(
                () -> assertThat(types.node(onTheTestsClassPath)).isEmpty(),
                () -> assertThat(types.node("java/util/ArrayList")).isPresent(),
                () -> assertThat(new TypeHierarchy(index("app/A", "java/lang/Object", "app/B", "java/lang/Object",
                                "app/C", "java/lang/Object"), Libraries.of(Assertions.class.getClassLoader()))
                        .node(onTheTestsClassPath))
                        .isPresent());
    }

    private static ClassIndex index(final String... namesAndSupers) {
        final Map<String, byte[]> bytes = new HashMap<>();
        for (int k = 0; k < namesAndSupers.length; k += 2) {
            bytes.put(namesAndSupers[k] + ".class", classFile(namesAndSupers[k], namesAndSupers[k + 1]));
        }
        return new ClassIndex(name -> Optional.ofNullable(bytes.get(name)), Arrays.asList(
                namesAndSupers[0], namesAndSupers[2], namesAndSupers[4]));
    }

    private static byte[] classFile(final String name, final String superName) {
        final ClassWriter w = new ClassWriter(0);
        w.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, name, null, superName, null);
        w.visitEnd();
        return w.toByteArray();
    }
}
