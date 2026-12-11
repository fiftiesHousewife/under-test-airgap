package io.github.fiftieshousewife.airgap.localstart.databases;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Value;

// How the application reaches a database server the loop started: its JDBC URL, which never holds the password, and
// the user and password the server made for it, which the loop writes beside each address setting.
@Value
class ServerAccess {
    String address;
    String user;
    String password;

    // Takes names, the settings that hold the system's address. Returns the user and password, in <prefix>.username and
    // <prefix>.password for each setting with a . in its name, the prefix being the name up to its last .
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
