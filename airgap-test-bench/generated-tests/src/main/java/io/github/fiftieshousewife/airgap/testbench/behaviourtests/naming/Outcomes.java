package io.github.fiftieshousewife.airgap.testbench.behaviourtests.naming;

import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

// Which behaviours become tests: only successes, a 2xx or a redirect followed to one, since a test of what the
// application does is what a change must keep, but not a form sent that wrote nothing and responded at its own address,
// which is the form shown again with what was wrong; and of those, one for each outcome in a class: the same status and
// the same tables written are the same outcome, whatever values were sent
public final class Outcomes {

    private static final int SUCCESS = 200;
    private static final int CLIENT_ERROR = 400;
    private static final List<String> FORMS = Arrays.asList("application/x-www-form-urlencoded", "multipart/form-data");

    private Outcomes() {
    }

    public static boolean isSuccess(final Map<?, ?> behaviour) {
        final int status = Values.number(behaviour, "status", 0);
        return status >= SUCCESS && status < CLIENT_ERROR && !isFormShownAgain(behaviour);
    }

    private static boolean isFormShownAgain(final Map<?, ?> behaviour) {
        final Object request = behaviour.get("request");
        final String type = request instanceof Map ? Values.text((Map<?, ?>) request, "content_type", "") : "";
        final String address = Values.text(behaviour, "address", "").split("\\?", 2)[0];
        return "POST".equals(Values.text(behaviour, "method", "")) && FORMS.stream().anyMatch(type::contains)
                && Values.texts(behaviour, "writes").isEmpty() && address.endsWith(Values.text(behaviour, "ended_at",
                        "\u0000"));
    }

    // The key two behaviours of one class share when they are the same outcome, so only the first is kept
    public static String key(final Map<?, ?> behaviour) {
        return Values.number(behaviour, "status", 0) + " " + new TreeSet<>(Values.texts(behaviour, "writes"));
    }
}
