package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.ClassIndex;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Libraries;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.TypeHierarchy;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.MethodInsnNode;

class DeclaredTest {

    private final Declared declared = new Declared(
            new TypeHierarchy(new ClassIndex(ignoredName -> Optional.empty(), Collections.emptyList()),
                    Libraries.NONE));

    @Test
    @DisplayName("A call may throw any unchecked exception, the JDK's too, and a checked one only if it declares it")
    void readsTheJdksExceptionsFromItsOwnClasses() {
        final MethodInsnNode parse = new MethodInsnNode(Opcodes.INVOKESTATIC, "java/time/LocalDate", "parse",
                "(Ljava/lang/CharSequence;Ljava/time/format/DateTimeFormatter;)Ljava/time/LocalDate;", false);
        final MethodInsnNode trim = new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/String", "trim",
                "()Ljava/lang/String;", false);
        final MethodInsnNode formatParse = new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/text/Format",
                "parseObject", "(Ljava/lang/String;)Ljava/lang/Object;", false);
        assertAll(
                () -> assertThat(declared.mayThrow(parse,
                        Collections.singletonList("java/time/format/DateTimeParseException"))).isTrue(),
                () -> assertThat(declared.mayThrow(trim, Collections.singletonList("java/text/ParseException")))
                        .isFalse(),
                () -> assertThat(declared.mayThrow(formatParse,
                        Collections.singletonList("java/text/ParseException"))).isTrue());
    }
}
