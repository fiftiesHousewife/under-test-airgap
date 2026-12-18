package io.github.fiftieshousewife.airgap.testbench.explore.nullkeys;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.function.BiFunction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

// The names a method reads a value by and turns into a class's constant, with the class: through a lookup passed a
// constant class and the text, through the class's own valueOf, and by its place among the constants
class EnumReadsTest {

    private static final String FIXTURE = "fixture/";

    private static Map<String, String> reads(final String type, final String method) throws IOException {
        return read(type, method, EnumReads::in);
    }

    private static Map<String, String> byPlace(final String method) throws IOException {
        return read("allocation/AllocationPlaces", method, EnumReads::byPlace);
    }

    private static Map<String, String> read(final String type, final String method,
            final BiFunction<String, MethodNode, Map<String, String>> reader) throws IOException {
        try (InputStream in = EnumReadsTest.class.getResourceAsStream(FIXTURE + type + ".class")) {
            final ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            final MethodNode found = node.methods.stream().filter(each -> each.name.equals(method)).findFirst()
                    .orElseThrow(IllegalArgumentException::new);
            return reader.apply(node.name, found);
        }
    }

    @Test
    void readsTheNameEachValueTurnedIntoAConstantWasReadByWithItsClass() throws IOException {
        final String fixture = "io/github/fiftieshousewife/airgap/testbench/explore/nullkeys/fixture/";
        final Map<String, String> lookup = reads("allocation/AllocationParser", "rule");
        final Map<String, String> ownValueOf = reads("other/OtherParser", "rule");

        assertAll(
                () -> assertThat(lookup).containsEntry("paymentAllocationRule", fixture + "allocation/AllocationType"),
                () -> assertThat(ownValueOf).containsEntry("paymentAllocationRule", fixture + "other/OtherType"));
    }

    @Test
    @DisplayName("A place read from the body, kept in a local or cast first, takes its constant; one from a row, none")
    void readsAPlaceFromTheBodyButNotFromARow() throws IOException {
        final String type =
                "io/github/fiftieshousewife/airgap/testbench/explore/nullkeys/fixture/allocation/AllocationType";
        assertAll(
                () -> assertThat(byPlace("fromBody")).containsExactly(Map.entry("ruleIndex", type)),
                () -> assertThat(byPlace("fromLocal")).containsExactly(Map.entry("localIndex", type)),
                () -> assertThat(byPlace("fromCast")).containsExactly(Map.entry("castIndex", type)),
                () -> assertThat(byPlace("fromRow")).isEmpty());
    }
}
