package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Approvals;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.PendingRepository;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import java.util.Arrays;
import java.util.Collections;
import java.util.OptionalInt;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class RecordedRowsTest {

    private static final String AT_THE_CALL = Approvals.class.getName() + ".create(Approvals.java:26)";
    private static final String ELSEWHERE = Approvals.class.getName() + ".create(Approvals.java:23)";
    private static final CallTo FIND = CallTo.builder()
            .owner(Type.getInternalName(PendingRepository.class))
            .name("findPending")
            .descriptor("(Ljava/lang/String;)Ljava/util/Optional;")
            .arguments(Collections.emptyList())
            .build();

    private static OptionalInt found(final FoundRows... rows) {
        return new RecordedRows(WalkFixtures.walker(), Arrays.asList(rows)).of(FIND);
    }

    @Test
    @DisplayName("A query is matched to the call on the line of the code that ran it, and to no other")
    void matchesAQueryByTheLineThatRanIt() {
        assertAll(
                () -> assertThat(found(new FoundRows(AT_THE_CALL, 2, false))).hasValue(2),
                () -> assertThat(found(new FoundRows(AT_THE_CALL, 0, true))).hasValue(0),
                () -> assertThat(found(new FoundRows(AT_THE_CALL, 0, false))).isEmpty(),
                () -> assertThat(found(new FoundRows(ELSEWHERE, 1, true))).isEmpty());
    }
}
