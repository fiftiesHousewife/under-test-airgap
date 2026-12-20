package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.LendRows.Client;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.LendRows.ClientWrapper;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.LendRows.Holiday;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.LendRows.Product;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.LendRows.ProductRepository;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.LendRows.Repositories;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

@SuppressFBWarnings(value = "NP_UNWRITTEN_FIELD", justification = "A fixture the walk reads, never runs")
public class Lend {

    private static final int LONG_TERMS = 12;
    private final ProductRepository products;
    private final ClientWrapper clients;
    private final Repositories others;
    private boolean strict;
    private boolean lenient;

    public Lend(final ProductRepository products, final ClientWrapper clients, final Repositories others) {
        this.products = products;
        this.clients = clients;
        this.others = others;
    }

    @SuppressWarnings("PMD.CyclomaticComplexity") // rows read, then a holiday check, are the shapes read
    public List<Object> create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        checkSent(body);
        final Product product = product(body);
        final Client client = client(body);
        checkRows(product, client);
        final Object calendar = calendar(body, product);
        final Object link = link(body);
        if (body.has("charges")) {
            throw new IllegalArgumentException("charges.not.supported");
        }
        if (others.holidays.findByDay(LocalDate.parse(body.get("day").getAsString())).isEmpty()) {
            throw new IllegalArgumentException("no.holiday");
        }
        if (isHoliday(LocalDate.parse(body.get("day").getAsString()), others.holidays.findByOffice(officeOf(body)))) {
            throw new IllegalArgumentException("date.on.holiday");
        }
        return Arrays.asList(product, client, group(body), calendar, link);
    }

    private static void checkSent(final JsonObject body) {
        if (!body.has("productId")) {
            throw new IllegalArgumentException("product.required");
        }
        checkOwnerSent(body);
        checkLinkSent(body);
    }

    private static void checkOwnerSent(final JsonObject body) {
        if (!body.has("clientId") && !body.has("groupId")) {
            throw new IllegalArgumentException("client.or.group.required");
        }
    }

    private static void checkLinkSent(final JsonObject body) {
        if (body.has("charges") && !body.has("linkId")) {
            throw new IllegalArgumentException("link.required");
        }
    }

    @SuppressWarnings("PMD.CyclomaticComplexity") // a find, a state under a sent field, and a second find
    private Product product(final JsonObject body) {
        final Product product = products.findById(body.get("productId").getAsLong())
                .orElseThrow(() -> new IllegalArgumentException("product.not.found"));
        if (body.has("tranche") && !product.isAllowsTranche()) {
            throw new IllegalArgumentException("tranche.not.allowed");
        }
        if (products.findByExternalId(body.get("externalId").getAsString()).isPresent()) {
            throw new IllegalArgumentException("external.id.taken");
        }
        return product;
    }

    private Client client(final JsonObject body) {
        final Client client = clients.findOne(body.get("clientId").getAsLong());
        if (client.isNotActive()) {
            throw new IllegalArgumentException("client.not.active");
        }
        if (client.getClosedBy() != null) {
            throw new IllegalArgumentException("client.closed");
        }
        return client;
    }

    private void checkRows(final Product product, final Client client) {
        if (product.getTerms().getCount() == 0) {
            throw new IllegalArgumentException("no.terms");
        }
        checkFlags(client);
    }

    private void checkFlags(final Client client) {
        if (client.isVip() && strict) {
            throw new IllegalArgumentException("vip.strict");
        }
        checkLenient(client);
    }

    private void checkLenient(final Client client) {
        if (!client.isVip() && lenient) {
            throw new IllegalArgumentException("not.vip.lenient");
        }
    }

    private long officeOf(final JsonObject body) {
        final Client owner = body.has("clientId") ? clients.findOne(body.get("clientId").getAsLong()) : null;
        return owner == null ? 0 : owner.getOfficeId();
    }

    private static boolean isHoliday(final LocalDate day, final List<Holiday> holidays) {
        return holidays.stream().anyMatch(h -> h.isOn(day));
    }

    private Object group(final JsonObject body) {
        return body.has("groupId")
                ? others.groups.findById(body.get("groupId").getAsLong())
                        .orElseThrow(() -> new IllegalArgumentException("group.not.found"))
                : null;
    }

    private Object calendar(final JsonObject body, final Product product) {
        if (body.has("calendarId")) {
            return others.calendars.findById(body.get("calendarId").getAsLong())
                    .orElseThrow(() -> new IllegalArgumentException("calendar.not.found"));
        }
        if (product.getTerms().getCount() > LONG_TERMS) {
            throw new IllegalArgumentException("calendar.for.long.terms");
        }
        return null;
    }

    private Object link(final JsonObject body) {
        return body.has("linkId")
                ? others.links.findById(body.get("linkId").getAsLong())
                        .orElseThrow(() -> new IllegalArgumentException("link.not.found"))
                : null;
    }
}
