package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.Office;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.OfficeRepository;

// POST /api/offices: an office needs only its name
public final class Offices {

    private final OfficeRepository offices;

    public Offices(final OfficeRepository offices) {
        this.offices = offices;
    }

    public String create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        if (!body.has("name")) {
            throw new IllegalArgumentException("office.name.required");
        }
        final Office office = offices.save(new Office(null, body.get("name").getAsString()));
        return created(office.id());
    }

    // The response to a create: the id of the row it made
    static String created(final long id) {
        final JsonObject created = new JsonObject();
        created.addProperty("resourceId", id);
        return created.toString();
    }
}
