package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The rows a table a behaviour wrote held after it are the first state a later behaviour met of it, checked leaving
// out what a test's run makes afresh; a table no later behaviour met is left unchecked
class RowsAfterTest {

    private static final String DELETED = "{\"method\":\"DELETE\",\"address\":\"/orders/1\",\"values\":{},\"given\":[],"
            + "\"status\":204,\"ended_at\":\"/orders/1\",\"statements\":[],\"writes\":[\"orders\",\"lines\"]}";
    private static final String LISTED = "{\"method\":\"GET\",\"address\":\"/orders\",\"values\":{},\"given\":[],"
            + "\"status\":200,\"ended_at\":\"/orders\",\"statements\":[],\"data\":[\"shop/customers@\","
            + "\"shop/orders@\"]}";

    @Test
    void takesTheFirstStateALaterBehaviourMetOfEachTableWritten() {
        final List<?> all = Values.list(Values.object(JsonText.parse("{\"behaviours\": [" + DELETED + ", " + LISTED
                + ", " + LISTED.replace("shop/orders@", "shop/orders@4") + "]}"), "behaviours"), "behaviours");
        assertThat(RowsAfter.of(all, 0)).containsExactly("shop/orders@;~made");
    }

    @Test
    void checksTheTablesARequestWroteAfterItIsSent(@TempDir final Path folder) throws IOException {
        final Map<String, String> sources = BehaviourTestsTest.written(folder, DELETED, LISTED);
        assertThat(sources.entrySet().stream().filter(each -> each.getValue().contains(".delete("))
                .map(Map.Entry::getValue).findFirst().orElse("")).contains(".statusCode(204);\n"
                + "        assertTablesHold(\"shop/orders@;~made\");\n    }");
    }
}
