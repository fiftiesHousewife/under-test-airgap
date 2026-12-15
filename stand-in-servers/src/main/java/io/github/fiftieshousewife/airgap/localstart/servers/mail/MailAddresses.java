package io.github.fiftieshousewife.airgap.localstart.servers.mail;

import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.SettingNames;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

// Where a mail system's stand-in listens, and whether the application trusts its certificate
final class MailAddresses {

    private static final List<String> THIS_MACHINE = Arrays.asList("localhost", "127.0.0.1", "[::1]", "::1");

    private MailAddresses() {
    }

    // The port of the system's own address, where no setting points the application elsewhere and the address is on
    // this machine, as an application that reads its mail server from its database dials it; else 0, a free port
    static int ownPort(final ExternalSystem system) {
        if (!system.getSettings().isEmpty()) {
            return 0;
        }
        return system.getAddresses().stream().map(MailAddresses::hostAndPort).filter(parts -> parts.length == 2
                && THIS_MACHINE.contains(parts[0].toLowerCase(Locale.ROOT))).map(parts -> port(parts[1]))
                .filter(port -> port > 0).findFirst().orElse(0);
    }

    // Whether a setting that trusts the stand-in's certificate is written for the system (see SettingNames), or the
    // system's own settings set one
    static boolean trusted(final ExternalSystem system) {
        return system.getSettings().stream().anyMatch(name -> SettingNames.isHost(name)
                && SettingNames.trustBeside(name) != null)
                || system.getAlso().keySet().stream().anyMatch(name -> name.endsWith(".ssl.trust"));
    }

    // smtp://host:port or host:port as its host and its port
    private static String[] hostAndPort(final String address) {
        final String bare = address.contains("://") ? address.substring(address.indexOf("://") + 3) : address;
        final int colon = bare.lastIndexOf(':');
        return colon < 0 ? new String[] {bare} : new String[] {bare.substring(0, colon), bare.substring(colon + 1)};
    }

    private static int port(final String text) {
        try {
            return Integer.parseInt(text.replace("/", ""));
        } catch (NumberFormatException notAPort) {
            return 0;
        }
    }
}
