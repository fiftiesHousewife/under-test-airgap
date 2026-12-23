package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CreateEndsTest {

    @Test
    @DisplayName("A create that got a 2xx is made in the first table its request made a row in, else the first saved")
    void namesTheCreatesOwnTable() {
        final Map<String, String> keys = new LinkedHashMap<>();
        keys.put("m_loan", "7");
        keys.put("m_loan_schedule", "21");
        final GraphLoop.Ended sent = ended(200);
        assertAll(
                () -> assertThat(CreateEnds.of(sent, keys, new TreeSet<>(keys.keySet())).getEnd().getText())
                        .isEqualTo("m_loan"),
                () -> assertThat(CreateEnds.of(sent, Collections.emptyMap(),
                        new TreeSet<>(Arrays.asList("m_note", "m_client"))).getEnd().getText()).isEqualTo("m_client"),
                () -> assertThat(CreateEnds.of(ended(400), keys, keys.keySet()).getEnd().getStep())
                        .isEqualTo(Next.Step.FAILED));
    }

    private static GraphLoop.Ended ended(final int status) {
        return new GraphLoop.Ended(Collections.emptyMap(), new GraphSent("1", status, "{}", null, 0));
    }
}
