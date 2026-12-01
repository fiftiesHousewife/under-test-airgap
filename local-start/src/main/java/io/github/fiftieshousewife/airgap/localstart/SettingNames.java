package io.github.fiftieshousewife.airgap.localstart;

import java.util.regex.Pattern;

/**
 * What a setting holds, judged by the last word of its name, separated by {@code .}, {@code _} or {@code -}, or begun
 * with a capital: a host ({@code db.host}, {@code DB_HOSTNAME}, {@code tenantHost}) or a port ({@code db.port},
 * {@code dbPort}). {@code ghost} is neither.
 */
public final class SettingNames {

    private static final Pattern HOST = Pattern.compile(
            "(?:^|[._-])(?i:host|hostname)$|[a-z0-9](?:Host|HostName|Hostname)$");
    private static final Pattern PORT = Pattern.compile("(?:^|[._-])(?i:port)$|[a-z0-9]Port$");

    private SettingNames() {
    }

    /** @return whether the setting holds only a host */
    public static boolean isHost(final String name) {
        return HOST.matcher(name).find();
    }

    /** @return whether the setting holds only a port */
    public static boolean isPort(final String name) {
        return PORT.matcher(name).find();
    }
}
