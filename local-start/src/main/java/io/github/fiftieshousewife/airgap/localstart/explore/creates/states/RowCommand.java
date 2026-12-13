package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

/**
 * A command on one row: an operation under the path of the create that made the row, sent the row's key in its path
 * and one of the values the document allows a field of it, such as {@code POST /accounts/{accountId}?command=activate}.
 */
@Value
@Builder(toBuilder = true)
public class RowCommand {

    Operation operation;
    String keyName;
    String field;
    String value;

    /**
     * @param key the row's key
     * @return the values it is sent, by name
     */
    public Map<String, String> values(final String key) {
        final Map<String, String> values = new LinkedHashMap<>();
        values.put(keyName, key);
        values.put(field, value);
        return values;
    }

    /** @return the operation and the value, as {@code POST /accounts/{accountId} activate} */
    public String name() {
        return operation.key() + " " + value;
    }
}
