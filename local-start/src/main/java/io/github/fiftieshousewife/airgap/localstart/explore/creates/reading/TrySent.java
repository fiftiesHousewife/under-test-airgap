package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import java.util.Collections;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

/**
 * One try sent to the application: its status, the text of its response, the messages of the exceptions its request
 * met, if the agent kept any, and the lines the SQL record gained while it ran; and the exception itself.
 */
@Value
@Builder(toBuilder = true)
public class TrySent {

    int status;
    String text;
    String thrown;
    String lines;
    Fault fault;
    @Builder.Default
    Map<String, String> missing = Collections.emptyMap();
}
