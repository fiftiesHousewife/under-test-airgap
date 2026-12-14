package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import java.io.File;
import java.net.URISyntaxException;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A NullPointerException whose message names the local that was null, as the JDK writes it: only the names that local
// was read by, not those of the other values the line uses
class NullLocalTest {

    private static final String AT = "io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.reading"
            + ".Transfers.sameCurrency:17";

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    private static Map<String, String> keysAlong(final String message) throws URISyntaxException {
        final File classes = new File(NullLocalTest.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        return new NullKeys(new ClassFiles(new ClassPathFiles(Collections.singletonList(classes))))
                .along(Collections.singletonList(ThrownAt.of(AT)), message);
    }

    @Test
    void readsOnlyTheNamesOfTheLocalTheMessageSaysWasNull() throws URISyntaxException {
        assertThat(keysAlong("Cannot invoke \"String.trim()\" because \"requestCurrency\" is null"))
                .containsOnlyKeys("currency");
    }

    @Test
    void readsTheLocalBySlotWhereTheClassKeepsNoNames() throws URISyntaxException {
        assertThat(keysAlong("Cannot invoke \"String.trim()\" because \"<local4>\" is null"))
                .containsOnlyKeys("currency");
    }

    @Test
    void readsEveryValueTheLineUsesWhenTheMessageNamesNone() throws URISyntaxException {
        assertThat(keysAlong(null)).containsKeys("currency", "accountId.currency");
    }
}
