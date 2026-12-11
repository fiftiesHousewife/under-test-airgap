package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// The order a lending application's creates run in, each scripted to wait or end as the real ones did
class CreateWorkListTest {

    private static final Map<String, Integer> LEVELS = new HashMap<>();
    private final List<String> madeWithSql = new ArrayList<>();

    static {
        LEVELS.put("m_office", 0);
        LEVELS.put("m_client", 1);
    }

    private static Next waitingOn(final String table) {
        return Next.waitOn(Lookup.builder().table(table).column("id").referred(true).build());
    }

    private static CreateRun create(final String name, final Next... runs) {
        final Deque<Next> left = new ArrayDeque<>(Arrays.asList(runs));
        return new CreateRun() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public Next run() {
                return left.size() > 1 ? left.poll() : left.peek();
            }
        };
    }

    private Map<String, Next> run(final Optional<String> failure, final CreateRun... creates) {
        return new CreateWorkList(LEVELS::get, lookup -> {
            madeWithSql.add(lookup.getTable());
            return failure;
        }).run(Arrays.asList(creates));
    }

    @Test
    void runsACreateAgainWhenAnotherMakesARowInTheTableItWaitsOn() {
        final Map<String, Next> ends = run(Optional.empty(),
                create("POST /loans", waitingOn("m_client"), Next.made("m_loan")),
                create("POST /clients", Next.made("m_client")));

        assertAll(
                () -> assertThat(ends.get("POST /loans").getStep()).isEqualTo(Next.Step.MADE),
                () -> assertThat(madeWithSql).isEmpty());
    }

    @Test
    void makesARowWithSqlInTheLowestTableWaitedOnWhenEveryCreateWaits() {
        final Map<String, Next> ends = run(Optional.empty(),
                create("POST /loans", waitingOn("m_client"), Next.made("m_loan")),
                create("POST /clients", waitingOn("m_office"), Next.made("m_client")));

        assertAll(
                () -> assertThat(madeWithSql).containsExactly("m_office"),
                () -> assertThat(ends.get("POST /loans").getStep()).isEqualTo(Next.Step.MADE));
    }

    @Test
    void endsACreateThatWaitsAgainOnTheLookupARowWasMadeWithSqlFor() {
        final Map<String, Next> ends = run(Optional.empty(), create("POST /clients", waitingOn("m_office")));

        assertAll(
                () -> assertThat(madeWithSql).containsExactly("m_office"),
                () -> assertThat(ends.get("POST /clients").getText()).contains("m_office"));
    }

    @Test
    void endsTheCreatesWaitingOnATableWhoseRowCouldNotBeMade() {
        final Map<String, Next> ends = run(Optional.of("NULL not allowed for column opening_date"),
                create("POST /clients", waitingOn("m_office")));

        assertThat(ends.get("POST /clients").getText()).isEqualTo("NULL not allowed for column opening_date");
    }
}
