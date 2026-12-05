package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.accepting.Acceptance;
import io.github.fiftieshousewife.airgap.localstart.accepting.Relaunch;
import io.github.fiftieshousewife.airgap.localstart.explore.Explorer;
import io.github.fiftieshousewife.airgap.localstart.playwright.PlaywrightTests;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;

// Once local start is done: what it built accepted, with automatic set to apply, and the explorer's behaviours written
// as Playwright tests; each a row of the console's ending.
@Builder
final class Afterwards {

    private final LocalStartSettings settings;
    private final File root;
    private final File folder;
    private final Relaunch relaunch;

    List<String> rows(final Outcome ended) throws IOException, InterruptedException {
        final List<String> rows = new ArrayList<>(ended.endingRows());
        if (!ended.isFinished()) {
            return rows;
        }
        if ("apply".equals(settings.getAutomatic())) {
            rows.addAll(Acceptance.builder().root(root).folder(folder).relaunch(relaunch).build().accept());
        }
        final File tests = playwrightTests();
        if (tests != null) {
            rows.add("[+] wrote the explorer's behaviours as Playwright tests, in " + tests);
        }
        return rows;
    }

    // The explorer's behaviours as Playwright tests, or null if the settings name no address to explore
    private File playwrightTests() throws IOException {
        if (settings.getExplore() == null || settings.getExplore().getBase() == null) {
            return null;
        }
        return PlaywrightTests.write(new File(folder, Explorer.BEHAVIOURS), settings.getExplore().getBase().toString(),
                new File(folder, "playwright"));
    }
}
