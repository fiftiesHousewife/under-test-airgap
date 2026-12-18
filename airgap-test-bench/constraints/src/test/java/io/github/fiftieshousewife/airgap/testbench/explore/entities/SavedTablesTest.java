package io.github.fiftieshousewife.airgap.testbench.explore.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SavedTablesTest {

    private static final String SERVICE = "io.github.fiftieshousewife.airgap.testbench.explore.entities.fixture"
            + ".CustomerService.";
    private static final String OPEN = SERVICE + "open(Ljava/lang/String;)"
            + "Lio/github/fiftieshousewife/airgap/testbench/explore/entities/fixture/Customer;";
    private static final String FIND = SERVICE + "find(J)"
            + "Lio/github/fiftieshousewife/airgap/testbench/explore/entities/fixture/Customer;";

    @Test
    @DisplayName("A method entered whose code saves through a store of an entity holds the entity's table, though the"
            + " request threw before the save")
    void readsTheTableOfTheEntityAMethodEnteredSaves() throws URISyntaxException {
        final SavedTables saved = new SavedTables(TestClasses.classes());

        assertAll(
                () -> assertThat(saved.of(Collections.singletonList(OPEN))).containsExactly("m_customer"),
                () -> assertThat(saved.of(Arrays.asList(FIND, "no.such.Type.method()V"))).isEmpty());
    }
}
