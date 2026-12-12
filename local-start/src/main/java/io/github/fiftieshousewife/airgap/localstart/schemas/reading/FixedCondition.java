package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Value;

/**
 * A column a statement compares with a value written in it rather than bound to a placeholder: {@code deleted = false}
 * holds the value {@code false}, and {@code closed_on IS NULL} holds null.
 */
@Value
@AllArgsConstructor(access = AccessLevel.PACKAGE)
public class FixedCondition {
    Reference column;
    String value;
}
