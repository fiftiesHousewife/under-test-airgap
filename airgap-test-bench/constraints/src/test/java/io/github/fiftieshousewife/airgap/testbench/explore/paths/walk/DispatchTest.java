package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls.Commands;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls.Overridden;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class DispatchTest {

    private static final String BUS = Type.getInternalName(Commands.Bus.class);
    private static final String CHECK = "(Ljava/lang/String;)V";
    private static final MethodRef ACCOUNT = new MethodRef(Type.getInternalName(Overridden.Account.class), "check",
            CHECK);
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

    @Test
    @DisplayName("A call on a class reads its method and each override in a subclass, a static call only its own")
    void readsEachOverride() {
        assertThat(createPaths()).satisfies(paths -> assertAll(
                () -> assertThat(paths).anyMatch(p -> p.contains("account.empty")),
                () -> assertThat(paths).anyMatch(p -> p.contains("savings.x")),
                () -> assertThat(paths).anyMatch(p -> p.contains("audit.long")),
                () -> assertThat(paths).noneMatch(p -> p.contains("savings.audit"))));
    }

    @Test
    @DisplayName("Where the requests ran some of a call's methods, only those are read")
    void readsOnlyTheOverridesTheRequestsRan() {
        WalkFixtures.walker().entered(new HashSet<>(Collections.singletonList(ACCOUNT)));
        assertThat(createPaths()).satisfies(paths -> assertAll(
                () -> assertThat(paths).noneMatch(p -> p.contains("savings.x")),
                () -> assertThat(paths).anyMatch(p -> p.contains("account.empty"))));
    }

    private static List<String> createPaths() {
        return WalkFixtures.paths(Overridden.class, "create", CHECK)
                .stream()
                .map(WalkFixtures::described)
                .collect(Collectors.toList());
    }
}
