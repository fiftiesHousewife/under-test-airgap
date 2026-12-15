package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import lombok.Builder;
import lombok.Value;

/**
 * How one POST endpoint ended when it ran alone from its stage's starting rows, as {@code outcome.json} in its folder
 * holds it (see {@code schema/airgap-endpoint-outcome.schema.json}); and, if it got no 2xx, its last try's status and
 * database errors, the {@link StopCause} they show, and the stop's text. Only whether it succeeded, and the table it
 * wrote a row in, are compared with the approved outcome: the rest is for the person reading it.
 */
@Value
@Builder(toBuilder = true)
public class EndpointOutcome {

    static final String SUCCEEDED = "succeeded";
    static final String SCHEMA = "https://raw.githubusercontent.com/fiftiesHousewife/under-test-airgap/main/schema/"
            + "airgap-endpoint-outcome.schema.json";

    String endpoint;
    int stage;
    String ended;
    String table;
    int tries;
    int status;
    @Builder.Default
    List<Integer> databaseErrors = Collections.emptyList();
    @Builder.Default
    String cause = "";
    @Builder.Default
    String reason = "";

    // The outcome of the endpoint's tries, as they ended and as its tries file read them, from stage 0 until set
    static EndpointOutcome of(final String endpoint, final Next next, final TriesFile tries) {
        final EndpointOutcome ended = builder().endpoint(endpoint).stage(0)
                .ended(next.isMade() ? SUCCEEDED : next.getStep().name().toLowerCase(Locale.ROOT))
                .table(next.isMade() ? Objects.toString(next.getText(), "") : "").tries(tries.count()).build();
        return next.isMade() ? ended : ended.toBuilder().status(tries.lastTryStatus())
                .databaseErrors(tries.lastTryErrors())
                .cause((tries.onlyNotFound(endpoint) ? StopCause.SWITCHED_OFF
                        : StopCause.of(next, tries.lastTryStatus(), tries.lastTryErrors())).written())
                .reason(Objects.toString(next.getText(), "")).build();
    }

    static EndpointOutcome read(final Map<?, ?> written) {
        return builder().endpoint(Values.text(written, "endpoint", "")).stage(Values.number(written, "stage", 0))
                .ended(Values.text(written, "ended", "")).table(Values.text(written, "table", ""))
                .tries(Values.number(written, "tries", 0)).status(Values.number(written, "status", 0))
                .databaseErrors(Values.numbers(written, "database_errors")).cause(Values.text(written, "cause", ""))
                .reason(Values.text(written, "reason", "")).build();
    }

    /** @return whether the endpoint reached a 2xx and wrote a row */
    public boolean hasSucceeded() {
        return SUCCEEDED.equals(ended);
    }

    Map<String, Object> written() {
        final Map<String, Object> written = new LinkedHashMap<>();
        written.put("$schema", SCHEMA);
        written.put("endpoint", endpoint);
        written.put("stage", stage);
        written.put("ended", ended);
        written.put("table", table);
        written.put("tries", tries);
        if (!hasSucceeded()) {
            written.put("status", status);
            written.put("database_errors", databaseErrors);
            written.put("cause", cause);
            written.put("reason", reason);
        }
        return written;
    }
}
