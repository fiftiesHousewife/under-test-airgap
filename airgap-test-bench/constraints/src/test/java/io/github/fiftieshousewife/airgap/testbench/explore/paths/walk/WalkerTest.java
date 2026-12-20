package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Checked;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Dated;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Handler;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.JsonBody;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Kinds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Lambdas;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Loans;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Mapped;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Ordered;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Parsed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Supported;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Thrown;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.MethodNode;

class WalkerTest {

    static final List<Class<?>> FIXTURES = Arrays.asList(Handler.class, Loans.class, Mapped.class, Lambdas.class,
            JsonBody.class, Dated.class, Kinds.class, Collected.class, Parsed.class, Supported.class, Ordered.class,
            Checked.class, Thrown.class);

    @Test
    @DisplayName("The paths to each error site in the fixtures' methods are those the spike found")
    void findsThePathsTheSpikeFound() throws IOException {
        assertThat(dump()).isEqualTo(expected());
    }

    @Test
    @DisplayName("A comparison with a static method's constant reads the constant the method returns")
    void readsTheConstantAStaticMethodReturns() {
        assertThat(WalkFixtures.paths(Handler.class, "limited", "(I)V"))
                .singleElement()
                .extracting(p -> p.getConditions().get(0).toString())
                .isEqualTo("p1 > 500");
    }

    static String dump() {
        return FIXTURES.stream()
                .flatMap(type -> WalkFixtures.walker().node(Type.getInternalName(type)).methods.stream()
                        .filter(WalkerTest::isHandler)
                        .map(m -> described(type, m)))
                .collect(Collectors.joining());
    }

    private static boolean isHandler(final MethodNode m) {
        return !m.name.startsWith("<") && !m.name.startsWith("lambda$");
    }

    private static String described(final Class<?> type, final MethodNode m) {
        return "== " + type.getSimpleName() + "." + m.name + m.desc + "\n"
                + WalkFixtures.paths(type, m.name, m.desc).stream()
                        .map(p -> "   " + WalkFixtures.described(p) + "\n")
                        .collect(Collectors.joining());
    }

    private static String expected() throws IOException {
        try (InputStream in = WalkerTest.class.getResourceAsStream("fixture-paths.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
