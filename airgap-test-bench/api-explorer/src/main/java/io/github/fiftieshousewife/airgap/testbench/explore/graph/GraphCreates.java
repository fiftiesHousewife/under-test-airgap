package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.Builder;
import lombok.Value;

/**
 * Sends creates through their handlers' graphs, each row a create needs made first through the API, its key put in the
 * field. A table's maker is the shortest create whose code saves rows in it, never the create itself nor one waiting
 * further up the chain. Each create's rows are made afresh, their own rows first. A field's row is asked for once, and
 * only at the body's top; a table no create makes keeps the document's value.
 */
@Builder
public final class GraphCreates {

    private static final Pattern WHOLE = Pattern.compile("-?\\d{1,18}");
    private static final Pattern TOP = Pattern.compile("[^.\\[]+");
    private final Through through;
    private final List<String> creates;
    private final Map<String, List<String>> kept = new LinkedHashMap<>();
    private final List<String> chain = new ArrayList<>();

    /** A create sent through its handler's graph. */
    public interface Through {
        /** @return each field the route its graph chose needs a row for, with the row's table */
        Map<String, String> needs(String create) throws IOException;

        /** @return the tables its code saves the rows it makes in */
        Set<String> makes(String create) throws IOException;

        /** @return how it ended, sent with the values given put in its body or its path, and more rows made as asked */
        Made sent(String create, Map<String, Object> given, Rows rows) throws IOException;
    }

    /** Makes a row a create turns out to need while it is sent, through the table's maker. */
    public interface Rows {
        /**
         * @return the key of the row made for the field, as the body sends it; none where the field isn't at the
         *     body's top, no create makes the table, its maker got no 2xx, or a row was asked for the field already
         */
        Optional<Object> made(String field, String table) throws IOException;
    }

    /** How a create ended, and the key of each row it made, by table. */
    @Value
    public static class Made {
        Next end;
        Map<String, String> keys;
    }

    /**
     * @param asked the creates to send, by their routes, as {@code POST /clients}
     * @return how each ended
     * @throws IOException if a request couldn't be sent
     */
    public Map<String, Next> run(final List<String> asked) throws IOException {
        final Map<String, Next> ended = new LinkedHashMap<>();
        for (final String create : asked) {
            ended.put(create, ran(create, Collections.emptySet()).getEnd());
            kept.put(create, new ArrayList<>(chain));
            chain.clear();
        }
        return ended;
    }

    /** @return each create's chain: the field each row went in and the create that made it, the rows made first */
    public Map<String, List<String>> chains() {
        return Collections.unmodifiableMap(kept);
    }

    // The create sent once each row it needs is made, its makers' own rows first; blocked by the first maker that
    // made no row of the table
    private Made ran(final String create, final Set<String> waiting) throws IOException {
        final Asking asking = new Asking(create, waiting);
        for (final Map.Entry<String, String> need : through.needs(create).entrySet()) {
            asking.made(need.getKey(), need.getValue());
            if (asking.blocking != null) {
                return new Made(Next.blocked(asking.blocking), Collections.emptyMap());
            }
        }
        return through.sent(create, asking.given, asking);
    }

    private static Optional<String> key(final Made made, final String table) {
        return made.getEnd().isMade() ? Optional.ofNullable(made.getKeys().get(table)) : Optional.empty();
    }

    // A key of digits as a number, as a body sends an id; any other as text
    private static Object asSent(final String key) {
        return WHOLE.matcher(key).matches() ? (Object) Long.valueOf(key) : key;
    }

    // The shortest create that makes rows in the table, of those not waiting for their own row
    private Optional<String> makerOf(final String table, final Set<String> above) throws IOException {
        final List<String> makers = new ArrayList<>();
        for (final String each : creates) {
            if (!above.contains(each) && through.makes(each).contains(table)) {
                makers.add(each);
            }
        }
        return makers.stream().min(Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder()));
    }

    // One create asking for its rows: the creates waiting above it, itself last, the keys of the rows made for it, and
    // the maker that made none
    private final class Asking implements Rows {

        private final String create;
        private final Set<String> above;
        private final Map<String, Object> given = new LinkedHashMap<>();
        private final Set<String> asked = new HashSet<>();
        private String blocking;

        Asking(final String create, final Set<String> waiting) {
            this.create = create;
            this.above = new LinkedHashSet<>(waiting);
            above.add(create);
        }

        @Override
        public Optional<Object> made(final String field, final String table) throws IOException {
            final Optional<String> maker = TOP.matcher(field).matches() && asked.add(field) ? makerOf(table, above)
                    : Optional.empty();
            if (!maker.isPresent()) {
                return Optional.empty();
            }
            final Optional<String> key = key(ran(maker.get(), above), table);
            if (!key.isPresent()) {
                blocking = maker.get();
                return Optional.empty();
            }
            given.put(field, asSent(key.get()));
            chain.add(String.format(Locale.ROOT, "%s: %s from %s", create, field, maker.get()));
            return Optional.of(given.get(field));
        }
    }
}
