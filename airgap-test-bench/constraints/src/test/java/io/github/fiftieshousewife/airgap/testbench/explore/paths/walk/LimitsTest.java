package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Coded;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Embedded;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Handler;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls.Wrapped;
import java.util.Collections;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.objectweb.asm.Type;

class LimitsTest {

    private static final Read COLLECTS = new Read(Collected.class, "validate", "(II)V");
    private static final Read CHECKS = new Read(Handler.class, "checked",
            "(L" + Type.getInternalName(Handler.class) + "$Rule;I)V");

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("limitsReached")
    @DisplayName("Each limit reached is listed by its setting and value")
    void listsEachLimitReached(final String setting, final int value, final Read read) {
        final Walker walker = WalkFixtures.limited(Limits.of(setting + "=" + value));
        walker.paths(Type.getInternalName(read.fixture), read.method, read.desc);
        assertThat(walker.bounds()).anyMatch(b -> b.contains(setting + " " + value + " reached: "));
    }

    @Test
    @DisplayName("An exception's code past the constructors followed is unknown, and says which limit it reached")
    void saysWhereAnExceptionsCodeIsPastTheLimit() {
        assertThat(WalkFixtures.limited(Limits.builder().exceptionHops(0).build())
                .exceptionCodes
                .of(Type.getInternalName(Coded.LoanNotFound.class), "(J)V", Collections.emptyMap()))
                .hasToString("?code, exceptionHops 0 reached");
    }

    @Test
    @DisplayName("A limit is given by name, and a name path reading has no limit for lists the names")
    void readsLimitsByName() {
        assertAll(
                () -> assertThat(Limits.of("ways=32, termSize=300").getTermSize()).isEqualTo(300),
                () -> assertThatThrownBy(() -> Limits.of("way=32")).hasMessageContaining("termSize"));
    }

    static Stream<Arguments> limitsReached() {
        return Stream.of(
                Arguments.of("paths", 1, COLLECTS),
                Arguments.of("callDepth", 0, COLLECTS),
                Arguments.of("deferredCalls", 0, CHECKS),
                Arguments.of("deferredWays", 0, CHECKS),
                Arguments.of("ways", 0, COLLECTS),
                Arguments.of("termSize", 1, new Read(Handler.class, "create", "(II)V")),
                Arguments.of("gatingDepth", -1, COLLECTS),
                Arguments.of("valueDepth", 0, COLLECTS),
                Arguments.of("fieldHops", 0, new Read(Embedded.class, "<init>",
                        "(Ljava/lang/String;Ljava/lang/String;)V")),
                Arguments.of("factoriesFollowed", 0, new Read(Wrapped.class, "create",
                        "(Ljava/lang/String;)Ljava/lang/String;")),
                Arguments.of("elementsHeld", 0, COLLECTS),
                Arguments.of("evaluationDepth", -1, COLLECTS));
    }

    private static final class Read {
        private final Class<?> fixture;
        private final String method;
        private final String desc;

        Read(final Class<?> fixture, final String method, final String desc) {
            this.fixture = fixture;
            this.method = method;
            this.desc = desc;
        }

        @Override
        public String toString() {
            return fixture.getSimpleName() + "." + method;
        }
    }
}
