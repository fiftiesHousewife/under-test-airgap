package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.ScriptedCreate.needing;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A create that looks up a row before its INSERT runs, as an office's create looks up its parent office, isn't known
// to make its table after the survey: another create's lookup of that table runs it before a row is made with SQL
class CreatesInOrderOwnersTest {

    private final List<String> madeWithSql = new ArrayList<>();

    @Test
    void runsAWaitingCreateWhoseTableIsUnknownBeforeMakingARowWithSql() {
        final Map<String, Next> ends = new CreatesInOrder(lookup -> {
            madeWithSql.add(lookup.getTable());
            return GivenRow.made("41");
        }, ignored -> 0).run(Arrays.asList(
                new ScriptedCreate("POST /clients", "m_client", needing("m_office"), Next.made("m_client")),
                new ScriptedCreate("POST /offices", "m_office", needing("m_code"), Next.made("m_office"))
                        .knownOnceMade()));

        assertAll(
                () -> assertThat(madeWithSql).containsExactly("m_code"),
                () -> assertThat(ends.get("POST /clients").getStep()).isEqualTo(Next.Step.SUCCEEDED));
    }
}
