package io.github.fiftieshousewife.airgap.dialects.recorded;

import lombok.Value;

/**
 * A value an application bound to a placeholder: its position from 1, the simple name of its Java class ({@code Long},
 * {@code String}, {@code Timestamp}), or {@code null} for SQL's null, and its text, or null where it isn't plain text,
 * such as a stream or bytes.
 */
@Value
public class BoundValue {

    int position;
    String type;
    String value;
}
