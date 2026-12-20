package io.github.fiftieshousewife.airgap.testbench.explore.paths.json;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonKey;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.ParsedJson;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Where a read of JSON starts, as the spike of the explorer's core reads it: a read by name from an object that isn't
 * itself JSON the analysis holds, such as a command object built round the request, reads the request's body when
 * that object is made from the handler's parameters. An object made from none, such as JSON stored in a row, is not
 * the body.
 */
public final class JsonRoots {

    private static final Set<Class<?>> JSON = new HashSet<>(Arrays.asList(JsonRead.class, JsonItem.class,
            JsonKey.class, ParsedJson.class));

    private JsonRoots() {
    }

    /**
     * @param object what a JSON read reads from
     * @return whether it stands for the request's body
     */
    public static boolean isRequest(final Expression object) {
        return !JSON.contains(object.getClass()) && object.readsParameters();
    }
}
