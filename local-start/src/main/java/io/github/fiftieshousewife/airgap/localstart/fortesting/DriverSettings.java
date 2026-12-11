package io.github.fiftieshousewife.airgap.localstart.fortesting;

import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

// The settings that give a database airgap's driver: the setting itself, the driver's setting beside it
// (driver-class-name beside url or jdbc-url, driverClassName beside jdbcUrl), and for Spring's data source, no schema
// made by Hibernate when the stand-in makes one.
final class DriverSettings {

    static final String DRIVER = "io.github.fiftieshousewife.airgap.standins.AirgapDriver";
    private static final String[][] BESIDE = {{"url", "driver-class-name"}, {"jdbc-url", "driver-class-name"},
        {"jdbcUrl", "driverClassName"}};

    private DriverSettings() {
    }

    static Map<String, String> forName(final String name, final String url, final boolean hasSchema) {
        final Map<String, String> each = new TreeMap<>();
        each.put(name, url);
        each.putAll(driverBeside(name));
        if (hasSchema && name.startsWith("spring.datasource.")) {
            each.put("spring.jpa.hibernate.ddl-auto", "none");
        }
        return each;
    }

    private static Map<String, String> driverBeside(final String name) {
        return Arrays.stream(BESIDE)
                .filter(pair -> name.endsWith("." + pair[0]))
                .collect(Collectors.toMap(pair -> name.substring(0, name.length() - pair[0].length()) + pair[1],
                        ignoredPair -> DRIVER, (ignoredFirst, last) -> last, TreeMap::new));
    }
}
