package example.airgap;

import java.util.Properties;

// The system's HTTP proxy, set to a stand-in for as long as it's open, then put back as it was.
final class SystemProxy implements AutoCloseable {

    private static final String[] KEYS = {"http.proxyHost", "http.proxyPort", "http.nonProxyHosts"};

    private final Properties before = new Properties();

    private SystemProxy() {
        for (final String key : KEYS) {
            final String value = System.getProperty(key);
            if (value != null) {
                before.setProperty(key, value);
            }
        }
    }

    // Sends plain HTTP through the stand-in, for every host but the machine itself
    static SystemProxy of(final StandInProxy proxy) {
        final SystemProxy restore = new SystemProxy();
        System.setProperty("http.proxyHost", proxy.address().getHostString());
        System.setProperty("http.proxyPort", String.valueOf(proxy.address().getPort()));
        System.setProperty("http.nonProxyHosts", "localhost");
        return restore;
    }

    @Override
    public void close() {
        for (final String key : KEYS) {
            final String value = before.getProperty(key);
            if (value == null) {
                System.clearProperty(key);
            } else {
                System.setProperty(key, value);
            }
        }
    }
}
