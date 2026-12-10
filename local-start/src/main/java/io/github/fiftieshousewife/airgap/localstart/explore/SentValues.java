package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.shared.text.SecretNames;
import java.util.LinkedHashMap;
import java.util.Map;

// The values a request is sent, as the explorer's log shows them: a field whose name says it holds a secret, and a
// value the explore settings give, such as a login's, are withheld, as ~withheld
final class SentValues {

    static final String WITHHELD = "~withheld";

    private SentValues() {
    }

    static Map<String, String> shown(final Behaviour sent) {
        final Map<String, String> shown = new LinkedHashMap<>();
        sent.getValues().forEach((name, value) -> shown.put(name, SecretNames.named(name) ? WITHHELD : value));
        sent.getGiven().forEach(name -> shown.put(name, WITHHELD));
        return shown;
    }
}
