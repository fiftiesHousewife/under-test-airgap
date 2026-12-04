package io.github.fiftieshousewife.airgap.localstart.choosing;

import io.github.fiftieshousewife.airgap.localstart.databases.DialectStandIns;
import io.github.fiftieshousewife.airgap.localstart.settings.Dialects;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.util.Collections;
import java.util.Locale;

// Only a database is told by protocol: a host's name says nothing of what it serves. Sybase is left to a person, its
// port and driver being shared with others.
final class DatabaseByProtocol {

    private static final String[][] DRIVERS = {{"org.postgresql.", "postgresql", "5432"},
        {"com.mysql.", "mysql", "3306"}, {"org.mariadb.jdbc.", "mysql", "3306"}, {"oracle.jdbc.", "oracle", "1521"},
        {"oracle.net.", "oracle", "1521"}, {"com.microsoft.sqlserver.", "sqlserver", "1433"},
        {"net.sourceforge.jtds.", "sqlserver", "1433"}};

    private DatabaseByProtocol() {
    }

    static ExternalSystem h2InDialectFor(final CallToUnknownSystem call) {
        final String address = "tcp".equals(call.getKind()) ? call.getTarget() : hostAtDriversPort(call);
        final String dialect = address == null ? null : Dialects.of(ExternalSystem.builder().id("chosen")
                .addresses(Collections.singletonList(address)).build());
        if (dialect == null) {
            return null;
        }
        return ExternalSystem.builder().id(idFor(address)).addresses(Collections.singletonList(address))
                .approach(DialectStandIns.APPROACH)
                .chosenBy("loop: " + dialect + " by " + ("tcp".equals(call.getKind()) ? "its port" : "its driver"))
                .build();
    }

    private static String hostAtDriversPort(final CallToUnknownSystem call) {
        if (!"host-lookup".equals(call.getKind())) {
            return null;
        }
        for (final String frame : call.getStack()) {
            for (final String[] driver : DRIVERS) {
                if (frame.startsWith(driver[0])) {
                    return call.getTarget() + ":" + driver[2];
                }
            }
        }
        return null;
    }

    private static String idFor(final String address) {
        final String host = address.substring(0, address.lastIndexOf(':'));
        return "db-" + host.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "-");
    }
}
