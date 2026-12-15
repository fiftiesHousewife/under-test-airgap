package example.airgap.gate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agent.Gate;
import java.lang.reflect.InvocationTargetException;
import org.junit.jupiter.api.Test;

/** Test code can't switch the agent off through the gate's own entry points, called by name or by reflection. */
class SwitchingOffTest {

    private static final String NOT_FOR = "is for the agent's own code, not example.airgap.gate.SwitchingOffTest";

    @Test
    void theGateRefusesTheEntryPointsThatWouldLetACallThrough() {
        assertAll(
                () -> assertThatThrownBy(() -> Gate.open(null)).hasMessageContaining("Gate.open " + NOT_FOR),
                () -> assertThatThrownBy(() -> Gate.ownWork()).hasMessageContaining("Gate.ownWork " + NOT_FOR),
                () -> assertThatThrownBy(() -> Gate.setProbing(null)).hasMessageContaining(NOT_FOR),
                () -> assertThatThrownBy(() -> Gate.allowForThread("db.example.invalid:5432"))
                        .hasMessageContaining("Gate.allowForThread " + NOT_FOR),
                () -> assertThatThrownBy(() -> Gate.class.getMethod("ownWork").invoke(null))
                        .isInstanceOf(InvocationTargetException.class).cause().hasMessageContaining(NOT_FOR),
                () -> assertThat(Gate.currentDecider()).as("the gate is still open").isNotNull(),
                () -> assertThat(Gate.isAllowed("db.example.invalid", 5432)).isFalse());
    }
}
