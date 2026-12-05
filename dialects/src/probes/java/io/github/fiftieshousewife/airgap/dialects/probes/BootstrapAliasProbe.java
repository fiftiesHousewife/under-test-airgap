package io.github.fiftieshousewife.airgap.dialects.probes;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Run with the bootstrapFunctions classes on the bootstrap class path, where the dialects module and its pack
 * functions are: H2 makes a function of a class naming only java.base types, and refuses one any of whose methods names
 * java.sql, which the bootstrap class loader can't see. Exits 1, saying which, if either does otherwise.
 */
public final class BootstrapAliasProbe {

    private BootstrapAliasProbe() {
    }

    /**
     * @param arguments none
     * @throws SQLException if H2 can't be reached
     */
    @SuppressForbidden("A probe the build runs; it says why it failed on standard error, as a program does")
    public static void main(final String... arguments) throws SQLException {
        try (Connection h2 = Probe.connect("Regular")) {
            final int baseOnly = Probe.refusal(h2, "CREATE ALIAS TWICE FOR"
                    + " 'io.github.fiftieshousewife.airgap.dialects.bootprobe.BaseOnlyFunctions.twice'");
            final int namingSql = Probe.refusal(h2, "CREATE ALIAS TWICE_TOO FOR"
                    + " 'io.github.fiftieshousewife.airgap.dialects.bootprobe.SqlNamingFunctions.twice'");
            if (baseOnly != 0 || namingSql == 0) {
                System.err.println("H2 made a function of a java.base-only class: " + (baseOnly == 0)
                        + "; of one naming java.sql: " + (namingSql == 0));
                System.exit(1);
            }
        }
    }
}
