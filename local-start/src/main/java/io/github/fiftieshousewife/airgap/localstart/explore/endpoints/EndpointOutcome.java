package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import lombok.Builder;
import lombok.Value;

/**
 * How one POST endpoint ended when it ran alone from its stage's starting rows, as {@code outcome.json} in its folder
 * holds it (see {@code schema/airgap-endpoint-outcome.schema.json}).
 */
@Value
@Builder
public class EndpointOutcome {

    static final String SCHEMA = "https://raw.githubusercontent.com/fiftiesHousewife/under-test-airgap/main/schema/"
            + "airgap-endpoint-outcome.schema.json";

    String endpoint;
    int stage;
    String ended;
    String table;
    int tries;

    /**
     * @param endpoint the POST endpoint, as {@code POST /clients}
     * @param next how its tries ended
     * @param tries how many requests its run sent
     * @return the outcome, from stage 0
     */
    public static EndpointOutcome of(final String endpoint, final Next next, final int tries) {
        return builder().endpoint(endpoint).stage(0).ended(next.getStep().name().toLowerCase(Locale.ROOT))
                .table(next.isMade() ? Objects.toString(next.getText(), "") : "").tries(tries).build();
    }

    static EndpointOutcome read(final Map<?, ?> written) {
        return builder().endpoint(Values.text(written, "endpoint", "")).stage(Values.number(written, "stage", 0))
                .ended(Values.text(written, "ended", "")).table(Values.text(written, "table", ""))
                .tries(Values.number(written, "tries", 0)).build();
    }

    /** @return whether the endpoint reached a 2xx and made a row */
    public boolean isMade() {
        return "made".equals(ended);
    }

    Map<String, Object> written() {
        final Map<String, Object> written = new LinkedHashMap<>();
        written.put("$schema", SCHEMA);
        written.put("endpoint", endpoint);
        written.put("stage", stage);
        written.put("ended", ended);
        written.put("table", table);
        written.put("tries", tries);
        return written;
    }
}
