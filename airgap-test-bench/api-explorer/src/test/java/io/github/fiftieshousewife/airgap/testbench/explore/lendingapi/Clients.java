package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.Client;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.ClientRepository;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.OfficeRepository;

// POST /api/clients: a client belongs to an office that must be there, and a mobile number, if given, starts with +
public final class Clients {

    private final OfficeRepository offices;
    private final ClientRepository clients;

    public Clients(final OfficeRepository offices, final ClientRepository clients) {
        this.offices = offices;
        this.clients = clients;
    }

    public String create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        if (!body.has("officeId") || !body.has("name")) {
            throw new IllegalArgumentException("client.office.and.name.required");
        }
        checkMobile(body);
        final long office = offices.findById(body.get("officeId").getAsLong())
                .orElseThrow(() -> new NotFound("office.not.found"))
                .id();
        return Offices.created(clients.save(new Client(null, office, body.get("name").getAsString())).id());
    }

    private static void checkMobile(final JsonObject body) {
        if (body.has("mobile") && !body.get("mobile").getAsString().startsWith("+")) {
            throw new IllegalArgumentException("client.mobile.international");
        }
    }
}
