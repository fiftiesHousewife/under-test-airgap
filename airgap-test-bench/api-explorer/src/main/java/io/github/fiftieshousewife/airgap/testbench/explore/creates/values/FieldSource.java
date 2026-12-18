package io.github.fiftieshousewife.airgap.testbench.explore.creates.values;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Where a field's value in a try came from: the state the field was in, as a word, and the value the tries hold for it
 * where it is the one sent. A list's item and a fresh row's key standing in for the one held have no value yet.
 */
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public final class FieldSource {

    @Getter private final String state;
    private final SentValue value;

    /**
     * @param states the state of each field the try sent, as a word, by its name
     * @param sending the texts the try sent
     * @param held the values the tries hold, by field
     * @return each field's source, in the order of the states
     */
    public static Map<String, FieldSource> of(final Map<String, String> states, final Map<String, String> sending,
            final Map<String, SentValue> held) {
        final Map<String, FieldSource> sources = new LinkedHashMap<>();
        states.forEach((field, state) -> sources.put(field, new FieldSource(state, Optional.ofNullable(held.get(field))
                .filter(value -> value.getText().equals(sending.get(field)))
                .orElse(null))));
        return sources;
    }

    /** @return the source as the log writes it: the state, and the value's source, fit and row where known */
    public Map<String, Object> shown() {
        final Map<String, Object> shown = new LinkedHashMap<>();
        shown.put("state", state);
        sent().ifPresent(sent -> {
            shown.put("source", lowered(sent.getSource()));
            shown.put("fit", lowered(sent.getFit()));
            sent.row().ifPresent(row -> shown.put("row", rowShown(row)));
        });
        return shown;
    }

    private static String lowered(final Enum<?> named) {
        return named.name().toLowerCase(Locale.ROOT);
    }

    private static Map<String, Object> rowShown(final RowOrigin row) {
        final Map<String, Object> shown = new LinkedHashMap<>();
        shown.put("table", row.getTable());
        shown.put("column", row.getColumn());
        shown.put("key", row.getKey());
        Optional.ofNullable(row.getMadeBy()).ifPresent(made -> shown.put("made_by", made));
        return shown;
    }

    /** @return the value sent, with its source and how it was fitted, where the tries hold it */
    public Optional<SentValue> sent() {
        return Optional.ofNullable(value);
    }
}
