package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.lookups;

import java.util.Map;

public final class LoanAssembler {

    private final ProductRepository products;
    private final ClientWrapper clients;
    private final ClientRepository byExternalId;

    public LoanAssembler(final ProductRepository products, final ClientWrapper clients,
            final ClientRepository byExternalId) {
        this.products = products;
        this.clients = clients;
        this.byExternalId = byExternalId;
    }

    public long assemble(final Map<String, Object> body) {
        checked((Long) body.get("officeId"));
        final Product product = products.findById((Long) body.get("productId")).orElseThrow(IllegalStateException::new);
        final Client client = clients.findOneWithNotFoundDetection((Long) body.get("clientId"));
        byExternalId.findByExternalId((String) body.get("externalId"));
        return product.getId() + client.getId() + (Long) body.get("officeId");
    }

    private void checked(final Long id) {
        verified(id);
    }

    private void verified(final Long id) {
        clients.findOneWithNotFoundDetection(id);
    }
}
