package io.github.fiftieshousewife.airgap.localstart.choosing;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.Builder;

/**
 * The loop choosing stand-ins for systems the settings don't list, as far as the settings' {@code automatic} allows.
 */
@Builder
public final class Choosing {

    private final LocalStartSettings settings;
    private final File root;
    private final File folder;
    @Builder.Default
    private final Progress progress = Progress.NONE;

    /**
     * @param calls calls that reached a system the settings don't list
     * @return the systems to start again with: none unless {@code automatic} is apply
     * @throws IOException if the chosen systems can't be written
     */
    public List<ExternalSystem> choose(final List<CallToUnknownSystem> calls) throws IOException {
        final boolean applying = "apply".equals(settings.getAutomatic());
        if (!applying && !"propose".equals(settings.getAutomatic())) {
            return Collections.emptyList();
        }
        final List<ExternalSystem> chosen = chosenFor(ChoosingRules.read(root), calls);
        chosen.forEach(system -> progress.row("[?] " + system.getAddresses().get(0) + " -> chose "
                + system.getApproach() + " (" + system.getChosenBy() + ")"));
        if (chosen.isEmpty()) {
            return chosen;
        }
        if (applying) {
            ChosenFile.addMissing(new File(root, LocalStartSettings.CHOSEN), chosen);
            return chosen;
        }
        final File proposal = new File(folder, ChosenFile.PROPOSED);
        ChosenFile.addMissing(proposal, chosen);
        progress.row("[?] proposed in " + proposal + "; set \"automatic\": \"apply\" to start with them");
        return Collections.emptyList();
    }

    static List<ExternalSystem> chosenFor(final ChoosingRules rules, final List<CallToUnknownSystem> calls) {
        final Map<String, ExternalSystem> chosen = new LinkedHashMap<>();
        calls.stream().map(rules::chosenFor).filter(Objects::nonNull)
                .forEach(system -> chosen.putIfAbsent(system.getId(), system));
        return new ArrayList<>(chosen.values());
    }
}
