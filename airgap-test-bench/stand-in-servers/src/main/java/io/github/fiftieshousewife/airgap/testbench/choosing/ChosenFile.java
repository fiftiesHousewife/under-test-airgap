package io.github.fiftieshousewife.airgap.testbench.choosing;

import io.github.fiftieshousewife.airgap.testbench.files.TextFiles;
import io.github.fiftieshousewife.airgap.testbench.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// A system already in the file is never replaced, so a person's edits stay.
final class ChosenFile {

    static final String PROPOSED = "chosen-systems.proposed.json";
    private static final String SCHEMA = "https://github.com/fiftieshousewife/under-test-airgap/schema/"
            + "airgap-chosen-systems.schema.json";

    private ChosenFile() {
    }

    static void addMissing(final File file, final List<ExternalSystem> chosen) throws IOException {
        final List<Object> systems = new ArrayList<>(Values.list(Values.object(JsonText.parse(TextFiles.readOr(file,
                "{}")), file.getName()), "systems"));
        chosen.stream()
                .filter(system -> !isListed(systems, system))
                .forEach(system -> systems.add(entryOf(system)));
        final Map<String, Object> written = new LinkedHashMap<>();
        written.put("$schema", SCHEMA);
        written.put("systems", systems);
        TextFiles.write(file, JsonWriting.of(written));
    }

    private static boolean isListed(final List<Object> systems, final ExternalSystem system) {
        return systems.stream().anyMatch(kept -> system.getId().equals(((Map<?, ?>) kept).get("id")));
    }

    private static Map<String, Object> entryOf(final ExternalSystem system) {
        final Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("id", system.getId());
        entry.put("addresses", system.getAddresses());
        entry.put("approach", system.getApproach());
        if (system.getSchema() != null) {
            entry.put("schema", system.getSchema());
        }
        entry.put("chosen_by", system.getChosenBy());
        return entry;
    }
}
