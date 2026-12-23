package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GraphCreatesTest {

    private static final String LOANS = "POST /loans";
    private static final String CLIENTS = "POST /clients";
    private static final String OFFICES = "POST /offices";

    @Test
    @DisplayName("A row a create needs is made first by the create that makes its table, and its key is sent")
    void makesARowFirstAndSendsItsKey() throws IOException {
        final Lending lending = new Lending();
        lending.run(Collections.singletonList(LOANS));
        assertThat(lending.requests).containsExactly("POST /offices {}", "POST /clients {officeId=1}",
                "POST /loans {clientId=2}");
    }

    @Test
    @DisplayName("Each create's rows are made afresh, so two creates share none")
    void makesEachCreatesRowsAfresh() throws IOException {
        final Lending lending = new Lending();
        lending.run(Arrays.asList(CLIENTS, LOANS));
        assertThat(lending.requests).containsExactly("POST /offices {}", "POST /clients {officeId=1}",
                "POST /offices {}", "POST /clients {officeId=3}", "POST /loans {clientId=4}");
    }

    @Test
    @DisplayName("A create whose maker got no 2xx is blocked by it, and is not sent")
    void blocksACreateWhoseMakerFailed() throws IOException {
        final Lending lending = new Lending();
        lending.failing = CLIENTS;
        final Map<String, Next> ended = lending.run(Collections.singletonList(LOANS));
        assertAll(
                () -> assertThat(ended.get(LOANS)).isEqualTo(Next.blocked(CLIENTS)),
                () -> assertThat(lending.requests).doesNotContain("POST /loans {}"));
    }

    @Test
    @DisplayName("A maker waiting for its own row further up the chain is passed over, so a cycle ends")
    void passesOverAMakerWaitingUpTheChain() throws IOException {
        final Lending lending = new Lending();
        lending.needed.put(OFFICES, Collections.singletonMap("headId", "m_client"));
        lending.run(Collections.singletonList(CLIENTS));
        assertThat(lending.requests).containsExactly("POST /offices {}", "POST /clients {officeId=1}");
    }

    @Test
    @DisplayName("Each create's chain holds the field each row went in and the create that made it")
    void recordsEachChain() throws IOException {
        final Lending lending = new Lending();
        final GraphCreates creates = lending.creates();
        creates.run(Collections.singletonList(LOANS));
        assertThat(creates.chains().get(LOANS)).containsExactly("POST /clients: officeId from POST /offices",
                "POST /loans: clientId from POST /clients");
    }

    @Test
    @DisplayName("A row a field inside the body needs is not made, as only a field at the top takes its key")
    void makesNoRowForAFieldInsideTheBody() throws IOException {
        final Lending lending = new Lending();
        lending.needed.put(LOANS, Collections.singletonMap("charges[0].clientId", "m_client"));
        lending.run(Collections.singletonList(LOANS));
        assertThat(lending.requests).containsExactly("POST /loans {}");
    }

    @Test
    @DisplayName("A field's row is asked for once, so a maker that failed is not run again for each request")
    void asksForAFieldsRowOnce() throws IOException {
        final Lending lending = new Lending();
        lending.failing = CLIENTS;
        lending.asking = true;
        lending.needed.put(LOANS, Collections.emptyMap());
        lending.run(Collections.singletonList(LOANS));
        assertThat(lending.requests).containsExactly("POST /loans {}", "POST /offices {}",
                "POST /clients {officeId=1}");
    }

    private static final class Lending implements GraphCreates.Through {

        private final Map<String, Map<String, String>> needed = new HashMap<>();
        private final Map<String, String> tables = new HashMap<>();
        private final List<String> requests = new ArrayList<>();
        private String failing = "";
        private boolean asking;
        private int keys;

        Lending() {
            needed.put(LOANS, Collections.singletonMap("clientId", "m_client"));
            needed.put(CLIENTS, Collections.singletonMap("officeId", "m_office"));
            tables.put(LOANS, "m_loan");
            tables.put(CLIENTS, "m_client");
            tables.put(OFFICES, "m_office");
        }

        GraphCreates creates() {
            return GraphCreates.builder().through(this).creates(Arrays.asList(LOANS, CLIENTS, OFFICES)).build();
        }

        Map<String, Next> run(final List<String> asked) throws IOException {
            return creates().run(asked);
        }

        @Override
        public Map<String, String> needs(final String create) {
            return needed.getOrDefault(create, Collections.emptyMap());
        }

        @Override
        public Set<String> makes(final String create) {
            return new TreeSet<>(Collections.singleton(tables.get(create)));
        }

        @Override
        public GraphCreates.Made sent(final String create, final Map<String, Object> given,
                final GraphCreates.Rows rows) throws IOException {
            requests.add(create + " " + new LinkedHashMap<>(given));
            if (asking && LOANS.equals(create)) {
                rows.made("clientId", "m_client");
                rows.made("clientId", "m_client");
            }
            if (failing.equals(create)) {
                return new GraphCreates.Made(Next.stopped("400"), Collections.emptyMap());
            }
            final String table = tables.get(create);
            return new GraphCreates.Made(Next.made(table), Collections.singletonMap(table, Integer.toString(++keys)));
        }
    }
}
