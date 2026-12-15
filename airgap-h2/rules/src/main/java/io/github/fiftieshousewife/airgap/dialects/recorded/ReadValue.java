package io.github.fiftieshousewife.airgap.dialects.recorded;

import lombok.Value;

/**
 * A value an application read from a result: its column, as {@code table.column} where the database names the table,
 * the simple name of its Java class, or {@code null} for SQL's null, and its text, or null where it isn't plain text.
 */
@Value
public class ReadValue {

    String column;
    String type;
    String value;
}
