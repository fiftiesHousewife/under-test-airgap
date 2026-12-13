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

// A lookup of a table whose create made rows, none meeting it, has the commands on those rows sent first: a row is
// made with SQL only when no command moves one so that it meets the lookup
class CreatesInOrderCommandsTest {

    private final List<String> madeWithSql = new ArrayList<>();

    private Map<String, Next> run(final boolean moved) {
        return new CreatesInOrder(lookup -> {
            madeWithSql.add(lookup.getTable());
            return GivenRow.made("41");
        }, ignored -> 0).commanding(ignored -> moved).run(Arrays.asList(
                new ScriptedCreate("POST /clients", "m_client", Next.made("m_client")),
                new ScriptedCreate("POST /loans", "m_loan", needing("m_client"), Next.made("m_loan"))));
    }

    @Test
    void movesARowTheCreateMadeBeforeMakingOneWithSql() {
        final Map<String, Next> ends = run(true);

        assertAll(
                () -> assertThat(madeWithSql).isEmpty(),
                () -> assertThat(ends.get("POST /loans").getStep()).isEqualTo(Next.Step.MADE));
    }

    @Test
    void makesARowWithSqlWhenNoCommandMovesOne() {
        run(false);

        assertThat(madeWithSql).containsExactly("m_client");
    }
}
