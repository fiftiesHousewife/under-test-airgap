package io.github.fiftieshousewife.airgap.testbench.settings;

import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;

/**
 * One system the application reaches, as the loop's settings or the external systems list name it: its addresses,
 * the stand-in approach chosen for it ({@code not-chosen} until a person chooses), the settings that hold its address,
 * the value that stands in for it, its kind (taken from its address when not given) and any other settings its
 * stand-in needs, for a database server the loop starts, the databases to make in it, and, for one H2 stands in for,
 * whether the loop infers its schema.
 */
@Getter
@Builder(toBuilder = true)
public final class ExternalSystem {

    static final String NOT_CHOSEN = "not-chosen";
    static final String KEEP_REFUSED = "keep-refused";
    static final List<String> KEYS = Arrays.asList("id", "addresses", "approach", "settings", "value",
            "kind", "also", "databases", "schema", "chosen_by");
    private static final Pattern PLAIN_ID = Pattern.compile("[A-Za-z0-9._-]+");
    private static final String INFER = "infer";

    private final String id;
    @Builder.Default
    private final List<String> addresses = Collections.emptyList();
    @Builder.Default
    private final String approach = NOT_CHOSEN;
    @Builder.Default
    private final List<String> settings = Collections.emptyList();
    private final String value;
    @Getter(AccessLevel.PACKAGE) private final String kind;
    @Builder.Default
    private final Map<String, String> also = Collections.emptyMap();
    @Builder.Default
    private final List<String> databases = Collections.emptyList();
    private final String schema;
    private final String chosenBy;

    /**
     * @param entry a {@code systems} entry of the loop's settings
     * @return the system it names
     */
    public static ExternalSystem of(final Map<?, ?> entry) {
        Values.onlyKnown(entry, KEYS, "a system");
        final String id = Values.text(entry, "id", "");
        if (!PLAIN_ID.matcher(id).matches()) {
            throw new IllegalArgumentException("a system's id must be letters, digits, ., _ or -: '" + id + "'");
        }
        return builder().id(id).schema(schemaOf(entry, id)).addresses(Values.texts(entry, "addresses"))
                .approach(Values.text(entry, "approach", NOT_CHOSEN)).settings(Values.texts(entry, "settings"))
                .value(Values.text(entry, "value", null)).kind(Values.text(entry, "kind", null))
                .also(Values.textMap(entry, "also")).databases(Values.texts(entry, "databases"))
                .chosenBy(Values.text(entry, "chosen_by", null)).build();
    }

    // The entry's schema setting, null or infer
    private static String schemaOf(final Map<?, ?> entry, final String id) {
        final String schema = Values.text(entry, "schema", null);
        if (schema != null && !INFER.equals(schema)) {
            throw new IllegalArgumentException("system '" + id + "' has schema '" + schema + "'; it may only be"
                    + " infer");
        }
        return schema;
    }

    // Takes node, a node of an external systems list in CALM form, with its metadata.under-test block. Returns the
    // system it names.
    static ExternalSystem ofCalmNode(final Map<?, ?> node) {
        final Map<?, ?> facts = Values.map(Values.map(node, "metadata"), "under-test");
        final Map<?, ?> standIn = Values.map(facts, "stand-in");
        final Map<String, Object> merged = new LinkedHashMap<>();
        merged.put("id", node.get("unique-id"));
        merged.put("addresses", facts.get("addresses"));
        merged.put("approach", standIn.get("approach"));
        merged.put("value", standIn.get("local-value"));
        merged.put("settings", standIn.get("settings"));
        merged.put("also", standIn.get("also"));
        return of(merged);
    }

    /** @return whether the loop infers its database's schema from the SQL the application sends */
    public boolean isInferringSchema() {
        return INFER.equals(schema);
    }

    /** @return whether its calls stay refused, and the loop starts again past them, as for a library's update check */
    public boolean isKeptRefused() {
        return KEEP_REFUSED.equals(approach);
    }

    /** @return whether a person has chosen how to stand in for it */
    public boolean isChosen() {
        return !NOT_CHOSEN.equals(approach);
    }

    /** @return its kind: as given, or else from its addresses' scheme ({@code jdbc:} is a database), or null */
    public String kindOrFromAddress() {
        return kind != null ? kind : Kinds.fromAddresses(addresses);
    }
}
