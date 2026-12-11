package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import lombok.Builder;
import lombok.Value;

/**
 * One try sent to the application: its status, the text of its response, the messages of the exceptions its request
 * met, if the agent kept any, and the lines the SQL record gained while it ran.
 */
@Value
@Builder(toBuilder = true)
public class TrySent {

    int status;
    String text;
    String thrown;
    String lines;
}
