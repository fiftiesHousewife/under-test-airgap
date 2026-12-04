package io.github.fiftieshousewife.airgap.dialects.calls;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

/**
 * One case of a stub: the in parameters' values it answers, by name, a null among them matching a null; its answers;
 * each out parameter's value after the call, by name; and its status, a function's return value. A case with no
 * values answers any call.
 */
@Getter
public final class StubCase {

    private final Map<String, String> when = new HashMap<>();
    private final List<Answer> answers = new ArrayList<>();
    private final Map<String, String> out = new HashMap<>();
    @Setter(AccessLevel.PACKAGE)
    private String status;

    /**
     * @param given each in parameter's value the call gave, by name, as text (see CallValues)
     * @return whether this case answers the call
     */
    public boolean answers(final Map<String, String> given) {
        return when.entrySet().stream().allMatch(value -> given.containsKey(value.getKey())
                && CallValues.same(value.getValue(), given.get(value.getKey())));
    }
}
