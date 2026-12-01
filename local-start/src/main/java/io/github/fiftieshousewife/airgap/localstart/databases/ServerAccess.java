package io.github.fiftieshousewife.airgap.localstart.databases;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Value;

/**
 * How the application reaches a database server the loop started: its JDBC URL, which never holds the password, and
 * the user and password the server made for it, which the loop writes beside each address setting.
 */
@Value
public class ServerAccess {
    String address;
    String user;
    String password;

    /**
     * @param names the settings that hold the system's address
     * @return the user and password, in {@code <prefix>.username} and {@code <prefix>.password} for each setting
     *     with a {@code .} in its name, the prefix being the name up to its last {@code .}
     */
    public Map<String, String> loginSettings(final List<String> names) {
        final Map<String, String> settings = new LinkedHashMap<>();
        for (final String name : names) {
            final int last = name.lastIndexOf('.');
            if (last > 0) {
                settings.put(name.substring(0, last) + ".username", user);
                settings.put(name.substring(0, last) + ".password", password);
            }
        }
        return settings;
    }

    @Override
    public String toString() {
        return "ServerAccess(" + address + ", " + user + ")";
    }
}
