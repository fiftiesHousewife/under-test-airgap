package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

/**
 * An action on one row: a POST under the path of the create that made the row, sent the row's key in its path, which
 * moves the row to another state. The action is named in one of three ways: by one of the values the document allows
 * a field of it, such as {@code POST /accounts/{accountId}?command=activate}; by a path of its own after the key, as
 * {@code POST /accounts/{accountId}/activate}; or by a verb after a colon, as
 * {@code POST /accounts/{accountId}:activate}. The two by path have no field.
 */
@Value
@Builder(toBuilder = true)
public class RowAction {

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
        if (field != null) {
            values.put(field, value);
        }
        return values;
    }

    /** @return the operation, with the field's value if it has one, as {@code POST /accounts/{accountId} activate} */
    public String name() {
        return field == null ? operation.key() : operation.key() + " " + value;
    }
}
