package io.github.fiftieshousewife.airgap.localstart.explore.prerequisites;

import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.Value;

// A row an endpoint needs first: the table a lookup found empty, the fields whose values reached it, its maker, and
// the rows that maker needs first in turn
@Value
@Builder
class Need {

    String table;
    Set<String> fields;
    Maker maker;
    List<Need> inner;

    // The tables at the ends of its chains, which are made first
    List<Need> outermost() {
        final List<Need> ends = new ArrayList<>();
        if (inner.isEmpty()) {
            ends.add(this);
        }
        inner.forEach(each -> ends.addAll(each.outermost()));
        return ends;
    }

    // The chain as lines, each a table, the fields that reached it and its maker, indented by its depth
    List<String> lines(final String indent) {
        final List<String> lines = new ArrayList<>();
        lines.add(indent + table + ", by " + String.join(", ", fields) + ": " + maker.described());
        inner.forEach(each -> lines.addAll(each.lines(indent + "  ")));
        return lines;
    }

    // A need as json() writes it, read back from an earlier run's map
    static Need from(final Map<?, ?> json) {
        return Need.builder().table(Values.text(json, "table", ""))
                .fields(new LinkedHashSet<>(Values.texts(json, "fields")))
                .maker(new Maker(Values.texts(json, "made_by"),
                        Maker.How.valueOf(Values.text(json, "found", "sql").toUpperCase(Locale.ROOT))))
                .inner(Values.list(json, "needs").stream().map(each -> from((Map<?, ?>) each))
                        .collect(Collectors.toList()))
                .build();
    }

    Map<String, Object> json() {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("table", table);
        json.put("fields", new ArrayList<>(fields));
        json.put("made_by", maker.getEndpoints());
        json.put("found", maker.getHow().named());
        final List<Object> needs = new ArrayList<>();
        inner.forEach(each -> needs.add(each.json()));
        json.put("needs", needs);
        return json;
    }
}
