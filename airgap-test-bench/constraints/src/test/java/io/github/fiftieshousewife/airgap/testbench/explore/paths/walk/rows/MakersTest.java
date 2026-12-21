package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.LendRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Makes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class MakersTest {

    private static final String HANDLER_DESCRIPTOR = "(Ljava/lang/String;)Ljava/lang/Object;";
    private static final Makers MAKERS = new Makers(new DbRows(WalkFixtures::walker));

    @Test
    @DisplayName("A handler makes the rows its code saves through a repository, through an interface and a lambda")
    void readsTheEntitiesAHandlerSaves() {
        assertAll(
                () -> assertThat(MAKERS.saves(handler("createProduct")))
                        .containsExactly(Type.getInternalName(LendRows.Product.class)),
                () -> assertThat(MAKERS.saves(handler("createClient")))
                        .containsExactly(Type.getInternalName(LendRows.Client.class)));
    }

    @Test
    @DisplayName("A command is handled by the class whose annotation names the entity and action the handler sends")
    void readsTheRowsOfTheCommandHandlerTheRequestNames() {
        assertThat(MAKERS.saves(handler("createProductByCommand")))
                .containsExactly(Type.getInternalName(LendRows.Product.class));
    }

    @Test
    @DisplayName("A handler that saves a row it found changes it, and makes none")
    void readsNothingWhereAHandlerSavesARowItFound() {
        assertThat(MAKERS.saves(handler("renameClient"))).isEmpty();
    }

    @Test
    @DisplayName("A handler that saves nothing makes no rows")
    void readsNothingWhereAHandlerSavesNothing() {
        assertThat(MAKERS.saves(handler("check"))).isEmpty();
    }

    private static MethodRef handler(final String name) {
        return new MethodRef(Type.getInternalName(Makes.class), name, HANDLER_DESCRIPTOR);
    }
}
