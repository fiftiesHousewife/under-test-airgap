package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.ScriptedCreate.needing;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

// What ends one create and lets the next run: rows the stand-in couldn't read, and a create that keeps asking for rows
class CreatesInOrderLimitsTest {

    private static Map<String, Next> run(final CreateRun... creates) {
        final int[] made = {0};
        return new CreatesInOrder(ignored -> GivenRow.made(String.valueOf(40 + ++made[0])), ignored -> 0)
                .run(Arrays.asList(creates));
    }

    private static CreateRun unread(final String name) {
        return new CreateRun() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public String reached() {
                return "";
            }

            @Override
            public Next run(final RowMaker rows) {
                throw new RowsUnread(new SQLException("Table \"m_tenant\" not found"));
            }
        };
    }

    @Test
    void endsACreateWhoseRowsCouldNotBeReadAndRunsTheNext() {
        final Map<String, Next> ends = run(unread("POST /clients"),
                new ScriptedCreate("POST /offices", "m_office", Next.made("m_office")));

        assertAll(
                () -> assertThat(ends.get("POST /clients").getText()).contains("m_tenant"),
                () -> assertThat(ends.get("POST /offices").getStep()).isEqualTo(Next.Step.SUCCEEDED));
    }

    // Each step asks for a row by another value, as a create whose conditions change each time
    @Test
    void endsACreateThatAsksForMoreRowsThanTheCap() {
        final Next[] asking = IntStream.rangeClosed(0, CreatesInOrder.MOST_ROWS_ASKED + 1)
                .mapToObj(each -> needing("m_fund", "v" + each)).toArray(Next[]::new);
        final Map<String, Next> ends = run(new ScriptedCreate("POST /loans", "m_loan", asking));

        assertThat(ends.get("POST /loans").getText()).contains(String.valueOf(CreatesInOrder.MOST_ROWS_ASKED));
    }
}
