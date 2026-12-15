package io.github.fiftieshousewife.airgap.testbench.settings;

import io.github.fiftieshousewife.airgap.testbench.files.TextFiles;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

final class SystemLists {

    private SystemLists() {
    }

    static boolean sameIdOrAddress(final ExternalSystem kept, final ExternalSystem chosen) {
        return kept.getId().equals(chosen.getId()) || kept.getAddresses().stream().anyMatch(address -> chosen
                .getAddresses().stream().anyMatch(other -> Addresses.match(other, address)));
    }

    static List<ExternalSystem> chosenIn(final String text) {
        return Values.list(Values.object(JsonText.parse(text), "the chosen systems"), "systems").stream()
                .map(entry -> ExternalSystem.of(Values.object(entry, "each chosen system")))
                .collect(Collectors.toList());
    }

    static List<ExternalSystem> fromCalm(final File list) throws IOException {
        final Object calm = JsonText.parse(TextFiles.read(list));
        return Values.list(calm instanceof Map ? (Map<?, ?>) calm : Collections.emptyMap(), "nodes").stream()
                .map(node -> ExternalSystem.ofCalmNode((Map<?, ?>) node)).collect(Collectors.toList());
    }
}
