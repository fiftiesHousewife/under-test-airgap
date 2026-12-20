package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SharingOutputTest {

    @Test
    @DisplayName("Equal terms are written once, and read back as one term")
    void writesEqualTermsOnce() throws IOException, ClassNotFoundException {
        final List<Term> terms = new ArrayList<>(Arrays.asList(large(), large()));
        final ByteArrayOutputStream shared = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new SharingOutput(shared)) {
            out.writeObject(terms);
        }
        final ByteArrayOutputStream plain = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(plain)) {
            out.writeObject(terms);
        }
        final List<?> read = read(shared.toByteArray());
        assertAll(
                () -> assertThat(read.get(0)).isSameAs(read.get(1)).isEqualTo(large()),
                () -> assertThat(shared.size()).isLessThan(plain.size() * 2 / 3));
    }

    @SuppressFBWarnings(value = "OBJECT_DESERIALIZATION", justification = "Reads back the bytes this test wrote")
    private static List<?> read(final byte[] bytes) throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            return (List<?>) in.readObject();
        }
    }

    private static Term large() {
        Term t = new Param(1);
        for (int i = 0; i < 20; i++) {
            t = CallTo.builder()
                    .owner("a/Owner")
                    .name("step" + i)
                    .descriptor("()V")
                    .receiver(t)
                    .arguments(Collections.singletonList(new Const(i)))
                    .build();
        }
        return t;
    }
}
