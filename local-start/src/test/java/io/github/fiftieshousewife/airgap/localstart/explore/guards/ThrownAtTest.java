package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ThrownAtTest {

    @Test
    void readsTheClassTheMethodAndTheLine() {
        assertThat(ThrownAt.of("a.b.Validator.check:12")).isEqualTo(new ThrownAt("a.b.Validator", "check", 12));
    }

    @Test
    void readsALambdaAndANestedClassAsTheJvmNamesThem() {
        assertThat(ThrownAt.of("a.b.Outer$Inner.lambda$check$0:1589"))
                .isEqualTo(new ThrownAt("a.b.Outer$Inner", "lambda$check$0", 1589));
    }

    @Test
    void readsAFrameWithNoLineAsLineZero() {
        assertThat(ThrownAt.of("a.b.Validator.check")).isEqualTo(new ThrownAt("a.b.Validator", "check", 0));
    }

    @Test
    void readsALineThatIsNotANumberAsLineZero() {
        assertThat(ThrownAt.of("a.b.Validator.check:Native")).isEqualTo(new ThrownAt("a.b.Validator", "check", 0));
    }

    @Test
    void readsAMethodWithNoClassAsInNoClass() {
        assertThat(ThrownAt.of("check:3")).isEqualTo(new ThrownAt("", "check", 3));
    }

    @Test
    void namesTheClassFileByItsPath() {
        assertThat(ThrownAt.of("a.b.Outer$Inner.check:1").path()).isEqualTo("a/b/Outer$Inner.class");
    }
}
