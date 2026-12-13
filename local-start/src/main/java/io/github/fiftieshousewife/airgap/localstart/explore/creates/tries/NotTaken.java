package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import lombok.Value;

/** A field a create's failure said the application doesn't take, with the value the try sent and the failure's text. */
@Value
public class NotTaken {

    String field;
    String value;
    String message;
}
