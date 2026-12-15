package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

// The names a method reads a value by and turns into a class's constant, with the class: through a lookup passed a
// constant class and the text, and through the class's own valueOf
class EnumReadsTest {

    private static final String FIXTURE = "fixture/";

    private static Map<String, String> reads(final String type, final String method) throws IOException {
        try (InputStream in = EnumReadsTest.class.getResourceAsStream(FIXTURE + type + ".class")) {
            final ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            final MethodNode found = node.methods.stream().filter(each -> each.name.equals(method)).findFirst()
                    .orElseThrow(IllegalArgumentException::new);
            return EnumReads.in(node.name, found);
        }
    }

    @Test
    void readsTheNameEachValueTurnedIntoAConstantWasReadByWithItsClass() throws IOException {
        final String fixture = "io/github/fiftieshousewife/airgap/localstart/explore/nullkeys/fixture/";
        final Map<String, String> lookup = reads("allocation/AllocationParser", "rule");
        final Map<String, String> ownValueOf = reads("other/OtherParser", "rule");

        assertAll(
                () -> assertThat(lookup).containsEntry("paymentAllocationRule", fixture + "allocation/AllocationType"),
                () -> assertThat(ownValueOf).containsEntry("paymentAllocationRule", fixture + "other/OtherType"));
    }
}
