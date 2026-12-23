package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics.ChangedStatics;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics.CollectedUnsupported;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics.ManySupported;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics.Ruled;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.StaticRead;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class StaticValuesTest {

    @Test
    @DisplayName("A static set built from texts is its initializer's term, a map filled after it is made stays read")
    void readsAStaticOnlyWhereItsInitializerLeavesItAsMade() {
        final ConstantFields.Cache constants = WalkFixtures.walker().constants();
        assertAll(
                () -> assertThat(constants.staticValue(Type.getInternalName(CollectedUnsupported.class), "SUPPORTED"))
                        .hasToString("new HashSet.<init>(Arrays.asList(collection{either[\"name\", \"amount\"]}))"),
                () -> assertThat(constants.staticValue(Type.getInternalName(Ruled.Rule.class), "BY_VALUE"))
                        .isInstanceOf(StaticRead.class));
    }

    @Test
    @DisplayName("A static another method fills, a subclass or an override changes, or one wrapped, given away or"
            + " written into after it is filled, stays read; one only read is its initializer's term")
    void readsAStaticChangedOutsideItsMakingAsItself() {
        final ConstantFields.Cache constants = WalkFixtures.walker().constants();
        final String owner = Type.getInternalName(ChangedStatics.class);
        assertAll(
                () -> assertThat(constants.staticValue(owner, "REGISTERED")).isInstanceOf(StaticRead.class),
                () -> assertThat(constants.staticValue(owner, "WRAPPED")).isInstanceOf(StaticRead.class),
                () -> assertThat(constants.staticValue(owner, "ADDED_TO")).isInstanceOf(StaticRead.class),
                () -> assertThat(constants.staticValue(owner, "CODES")).isInstanceOf(StaticRead.class),
                () -> assertThat(constants.staticValue(owner, "INHERITED")).isInstanceOf(StaticRead.class),
                () -> assertThat(constants.staticValue(owner, "CHECKED")).isInstanceOf(StaticRead.class),
                () -> assertThat(constants.staticValue(owner, "READ_ONLY")).isNotInstanceOf(StaticRead.class));
    }

    @Test
    @DisplayName("A static set of more texts than the walk keeps of a collection made in a loop is read whole")
    void readsAStaticSetLargerThanTheElementsBound() {
        assertThat(WalkFixtures.walker().constants().staticValue(Type.getInternalName(ManySupported.class),
                        "SUPPORTED"))
                .asString()
                .contains("\"field00\"", "\"field39\"");
    }
}
