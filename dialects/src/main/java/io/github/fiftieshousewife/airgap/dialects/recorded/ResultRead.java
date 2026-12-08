package io.github.fiftieshousewife.airgap.dialects.recorded;

import java.util.List;
import lombok.Builder;
import lombok.Value;

/**
 * A result an application read from a stand-in: the SQL of the statement it came from, the method that gave it
 * ({@code executeQuery}, {@code getResultSet} or {@code getGeneratedKeys}), the rows the application moved to, whether
 * it read to the end, so the rows are all there were, and the values it read, the first {@value Reading#MOST_VALUES}.
 */
@Value
@Builder(toBuilder = true)
public class ResultRead {

    String sql;
    String made;
    int rows;
    boolean whole;
    List<ReadValue> values;
}
