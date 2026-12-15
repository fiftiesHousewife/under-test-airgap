package example.airgap;

import java.io.IOException;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.util.Collections;
import java.util.List;

// A proxy selector that picks one proxy for every request, as the JDK 9 ProxySelector.of does.
final class FixedProxySelector extends ProxySelector {

    private final Proxy proxy;

    FixedProxySelector(final Proxy proxy) {
        this.proxy = proxy;
    }

    @Override
    public List<Proxy> select(final URI uri) {
        return Collections.singletonList(proxy);
    }

    @Override
    public void connectFailed(final URI uri, final SocketAddress address, final IOException failure) {
        // The tests' proxies are stand-ins, or refused by the agent; nothing to note.
    }
}
