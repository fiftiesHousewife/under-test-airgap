package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Value;

/** Two columns a statement compares with each other, such as {@code o.customer_id = c.id}. */
@Value
@AllArgsConstructor(access = AccessLevel.PACKAGE)
public class Join {
    Reference left;
    Reference right;
}
