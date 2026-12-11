package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import lombok.Builder;
import lombok.Value;

/**
 * One try sent to the application: its status, the text of its response and of the exceptions its request met, and
 * the lines the SQL record gained while it ran.
 */
@Value
@Builder(toBuilder = true)
public class TrySent {

    int status;
    String text;
    String lines;
}
