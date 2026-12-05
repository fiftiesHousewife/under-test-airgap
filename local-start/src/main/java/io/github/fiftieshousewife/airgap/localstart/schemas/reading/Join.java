package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import lombok.Value;

/** Two columns a statement compares with each other, such as {@code o.customer_id = c.id}. */
@Value
public class Join {
    Reference left;
    Reference right;
}
