package io.github.fiftieshousewife.airgap.testbench.explore.graph;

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

// Lending's creates as the graph would send them: a loan needs a client's row, a client an office's; each create gets
// a 2xx, its key counted from 1, but the one set failing, and the one set unread has no handler to read
final class Lending implements CreateThrough {

    static final String LOANS = "POST /loans";
    static final String CLIENTS = "POST /clients";
    static final String OFFICES = "POST /offices";

    final Map<String, Map<String, String>> needed = new HashMap<>();
    final List<String> requests = new ArrayList<>();
    String failing = "";
    String unread = "";
    boolean asking;
    private final Map<String, String> tables = new HashMap<>();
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
    public Map<String, String> needs(final String create) throws IOException {
        if (unread.equals(create)) {
            throw new IOException("no handler is found for " + create);
        }
        return needed.getOrDefault(create, Collections.emptyMap());
    }

    @Override
    public Set<String> makes(final String create) {
        return new TreeSet<>(Collections.singleton(tables.get(create)));
    }

    @Override
    public CreateThrough.Made sent(final String create, final Map<String, Object> given,
            final CreateThrough.Rows rows) throws IOException {
        requests.add(create + " " + new LinkedHashMap<>(given));
        if (asking && LOANS.equals(create)) {
            rows.made("clientId", "m_client");
            rows.made("clientId", "m_client");
        }
        if (failing.equals(create)) {
            return new CreateThrough.Made(Next.stopped("400"), Collections.emptyMap());
        }
        final String table = tables.get(create);
        return new CreateThrough.Made(Next.made(table), Collections.singletonMap(table, Integer.toString(++keys)));
    }
}
