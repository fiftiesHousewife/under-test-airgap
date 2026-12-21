package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls.Commands;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.util.Collections;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class DispatchTest {

    private static final String BUS = Type.getInternalName(Commands.Bus.class);
    private static final String HANDLE = "(" + Type.getDescriptor(Commands.Command.class) + ")V";

    @AfterEach
    void forgetTheRecord() {
        WalkFixtures.walker().entered(Collections.emptySet());
    }

    @Test
    @DisplayName("Of many implementations, those the requests were recorded entering are read, whatever their names")
    void readsTheImplementationsTheRequestsEntered() {
        final MethodRef deleteClient = new MethodRef(Type.getInternalName(Commands.DeleteClient.class), "handle",
                HANDLE);
        WalkFixtures.walker().entered(Collections.singleton(deleteClient));
        assertThat(WalkFixtures.walker().targets(BUS, "handle", HANDLE)).containsExactly(deleteClient);
    }

    @Test
    @DisplayName("With no implementation recorded entered, those whose annotations' text the handler loads are read")
    void readsTheNamedImplementationsWithNoRecord() {
        WalkFixtures.walker().handling(new MethodRef(Type.getInternalName(Commands.class), "createLoan",
                "(" + Type.getDescriptor(Commands.Bus.class) + "I)V"));
        assertThat(WalkFixtures.walker().targets(BUS, "handle", HANDLE)).extracting(MethodRef::getOwner)
                .containsExactly(Type.getInternalName(Commands.CreateLoan.class));
    }
}
