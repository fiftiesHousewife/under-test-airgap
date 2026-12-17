package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.lookups;

public final class ClientWrapper {

    private final ClientRepository clients;

    public ClientWrapper(final ClientRepository clients) {
        this.clients = clients;
    }

    public Client findOneWithNotFoundDetection(final Long id) {
        return findOneWithNotFoundDetection(id, false);
    }

    public Client findOneWithNotFoundDetection(final Long id, final boolean loaded) {
        final Client client = clients.findById(id).orElseThrow(() -> new IllegalArgumentException("client"));
        return loaded ? client : null;
    }
}
