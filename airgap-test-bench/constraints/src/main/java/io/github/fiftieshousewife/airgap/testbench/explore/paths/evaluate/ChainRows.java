package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.kinds.RowRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Value;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The rows the chain made before this request, by kind and id, each held as what its create request sent: a loan's
 * client is the client the chain made, and its activation date the one the client's create sent. With none, as
 * {@code NONE} holds, a read by id is undecided.
 */
public final class ChainRows {

    public static final ChainRows NONE = new ChainRows();
    private final Map<String, Map<String, Map<String, Object>>> byKind = new HashMap<>();
    private final Map<String, List<Object>> idsByKind = new HashMap<>();

    /**
     * @param kind the kind of row, as a repository's class names it: {@code client} for {@code ClientRepository}
     * @param id the row's id
     * @param sent what the row's create request sent
     * @return these rows and that one
     */
    public ChainRows with(final String kind, final Object id, final Map<String, Object> sent) {
        final ChainRows rows = new ChainRows();
        byKind.forEach((each, ids) -> rows.byKind.put(each, new HashMap<>(ids)));
        idsByKind.forEach((each, ids) -> rows.idsByKind.put(each, new ArrayList<>(ids)));
        rows.byKind.computeIfAbsent(kind, ignored -> new HashMap<>()).put(String.valueOf(id), sent);
        rows.idsByKind.computeIfAbsent(kind, ignored -> new ArrayList<>()).add(id);
        return rows;
    }

    /**
     * @param call a call in a condition
     * @return the ids of the rows the chain made of the kind the call reads by id, if it reads one
     */
    public List<Object> idsReadBy(final CallOf call) {
        return RowRead.kindOf(call)
                .map(kind -> idsByKind.getOrDefault(kind, Collections.emptyList()))
                .orElse(Collections.emptyList());
    }

    /**
     * @param name a field's name
     * @return what each row the chain made holds under that name, as a loan takes its product's number of repayments
     */
    public List<Object> named(final String name) {
        final List<Object> values = new ArrayList<>();
        byKind.values().forEach(ids -> ids.values().stream()
                .map(sent -> sent.get(name))
                .filter(value -> value != null && !(value instanceof Map))
                .forEach(values::add));
        return values;
    }

    // The row of this kind with this id: none if the chain made rows of the kind but not this one, undecided if it
    // made none of the kind
    Value find(final String kind, final Object id) {
        if (!byKind.containsKey(kind)) {
            return Value.undecided();
        }
        return Optional.ofNullable(byKind.get(kind).get(String.valueOf(id)))
                .map(sent -> Value.of(new Row(Collections.unmodifiableMap(sent))))
                .orElse(Value.of(null));
    }
}
