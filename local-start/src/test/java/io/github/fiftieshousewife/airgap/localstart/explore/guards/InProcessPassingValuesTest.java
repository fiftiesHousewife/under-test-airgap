package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class InProcessPassingValuesTest {

    private static final String FIXTURE = "io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture.";
    private static final String MEMBER = "io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture.Member";

    private static InProcessPassingValues values() {
        return new InProcessPassingValues(InProcessPassingValuesTest.class.getClassLoader());
    }

    // The value of the level field of the fixture entity that makes the check true
    private static Optional<Object> passing(final String entity, final String method, final Object... candidates) {
        return values().passing(Guard.builder().entity(FIXTURE + entity)
                .method(method).passes(true).candidates(Arrays.asList(candidates)).build(), "level");
    }

    private static Guard notActive(final Object... candidates) {
        return Guard.builder().entity(MEMBER).method("isNotActive").descriptor("()Z").passes(false)
                .candidates(Arrays.asList(candidates)).build();
    }

    @Test
    void findsTheValueOfTheFieldThatPassesTheCheck() {
        assertThat(values().passing(notActive(1, 0, "status", 100, 300,
                600), "status")).contains(300);
    }

    @Test
    void findsNothingWhenNoCandidatePasses() {
        assertThat(values().passing(notActive(100, 600), "status"))
                .isEmpty();
    }

    @Test
    void findsTheValueThatMakesTheCheckTrueWhenTrueIsWhatPasses() {
        assertThat(values().valueFor(Guard.builder()
                .entity(MEMBER).method("isActive").passes(true).candidates(Arrays.asList(100, 300)).build(), "status"))
                .contains("300");
    }

    @Test
    void findsTheTrueOrFalseThatPassesWrittenAsTheFieldsConverterWritesIt() {
        assertThat(values().valueFor(Guard.builder().entity(FIXTURE + "Booking").method("isActive").passes(false)
                .candidates(Collections.emptyList()).build(), "active")).contains("N");
    }

    @Test
    void setsAFieldTheEntityInheritsFromTheClassItExtends() {
        assertThat(values().passing(Guard.builder()
                .entity(FIXTURE + "Guest").method("isNotActive").passes(false).candidates(Arrays.asList(100, 300))
                .build(), "status")).contains(300);
    }

    @Test
    void passesOverAValueOnWhichTheCheckFailsToRun() {
        assertThat(passing("Ledger", "isOpen", 0, 2)).contains(2);
    }

    @Test
    void passesOverAValueTheFieldCannotHold() {
        assertThat(passing("Ledger", "isOpen", "two", 1.5, 2)).contains(2);
    }

    @Test
    void findsNothingForAnEntityWithNoConstructorTakingNothing() {
        assertThat(passing("Account", "isOpen", 1)).isEmpty();
    }

    @Test
    void findsNothingForAnEntityNotOnTheClassPathAFieldItLacksOrACheckItLacks() {
        assertAll(
                () -> assertThat(passing("Missing", "isOpen", 1)).isEmpty(),
                () -> assertThat(values().passing(notActive(300),
                        "missing")).isEmpty(),
                () -> assertThat(passing("Ledger", "isMissing", 2)).isEmpty());
    }
}
