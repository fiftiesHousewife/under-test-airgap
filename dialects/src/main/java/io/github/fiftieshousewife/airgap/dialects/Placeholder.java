package io.github.fiftieshousewife.airgap.dialects;

import lombok.Value;

/**
 * A placeholder of a call the stand-in answers itself, a stub's, told to a {@link StatementListener}: the call as the
 * application prepared it, the placeholder's position from 1, and the method it was set by, such as {@code setInt},
 * or {@code registerOutParameter}. It is what the agent's hooks would see of a driver's own statement.
 */
@Value
public class Placeholder {

    String sql;
    int position;
    String setter;
}
