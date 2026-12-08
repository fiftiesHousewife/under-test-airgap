package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import org.junit.jupiter.api.Test;

// Values shown are kept by name, any case, a few each and never a template's.
class SeenTest {

    @Test
    void keepsWhatWasShownByNameAndNeverATemplatesText() {
        final Seen seen = new Seen();
        seen.offer("officeId", "1");
        seen.offer("OFFICEID", "2");
        seen.offer("officeId", "${office.id}");
        assertThat(seen.under(Collections.singleton("officeid"))).containsExactly("1", "2");
    }
}
