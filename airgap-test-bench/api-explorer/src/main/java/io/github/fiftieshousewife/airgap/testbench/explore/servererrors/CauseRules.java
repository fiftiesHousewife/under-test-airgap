package io.github.fiftieshousewife.airgap.testbench.explore.servererrors;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;
import java.util.stream.Collectors;

// The rules that sort a server error's exception into a cause, read from the loop's own server-error-causes.json
final class CauseRules {

    private CauseRules() {
    }

    static List<CauseRule> read() throws IOException {
        try (InputStream in = CauseRules.class.getResourceAsStream(ServerFaults.RULES_FILE)) {
            if (in == null) {
                throw new IOException(String.format(Locale.ROOT, "the loop's own %s is missing from its jar",
                        ServerFaults.RULES_FILE));
            }
            final Map<?, ?> read = (Map<?, ?>) JsonText.parse(new Scanner(in, "UTF-8").useDelimiter("\\A").next());
            return Values.list(read, "rules").stream().map(rule -> (Map<?, ?>) rule).map(rule -> CauseRule.builder()
                    .cause(Values.text(rule, "cause", "")).exceptions(new HashSet<>(Values.texts(rule, "exceptions")))
                    .message((String) rule.get("message")).act(Values.text(rule, "act", "report")).build())
                    .collect(Collectors.toList());
        }
    }
}
