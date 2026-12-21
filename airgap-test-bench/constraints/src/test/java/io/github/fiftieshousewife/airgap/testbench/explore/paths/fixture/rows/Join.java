package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.LendRows.ClientRepository;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.LendRows.GroupRepository;
import java.util.Arrays;
import java.util.List;

@SuppressFBWarnings(
        value = {"UWF_UNWRITTEN_FIELD", "NP_UNWRITTEN_FIELD"},
        justification = "A fixture the walk reads, never runs")
public class Join {

    private ClientRepository clients;
    private GroupRepository groups;

    public List<Object> create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        final Long clientId = longNamed(body, "clientId");
        if (clientId == null) {
            throw new IllegalArgumentException("client.required");
        }
        checkGroup(body);
        final Object client = clients.findById(clientId)
                .orElseThrow(() -> new IllegalArgumentException("client.not.found"));
        return Arrays.asList(client, group(body));
    }

    private static void checkGroup(final JsonObject body) {
        if (exists(body, "groupId") && longNamed(body, "groupId") == null) {
            throw new IllegalArgumentException("group.cannot.be.blank");
        }
    }

    private Object group(final JsonObject body) {
        return exists(body, "groupId")
                ? groups.findById(body.get("groupId").getAsLong())
                        .orElseThrow(() -> new IllegalArgumentException("group.not.found"))
                : null;
    }

    private static boolean exists(final JsonObject body, final String name) {
        return body != null && body.has(name);
    }

    private static Long longNamed(final JsonObject body, final String name) {
        final JsonElement value = body.get(name);
        return value == null || value.isJsonNull() ? null : value.getAsLong();
    }
}
