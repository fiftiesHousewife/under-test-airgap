package io.github.fiftieshousewife.airgap.localstart.explore.record;

import io.github.fiftieshousewife.airgap.localstart.types.TableFile;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

// The table from the stand-in database's error codes to the kind of failure each shows: database-errors.json beside
// this class (schema/airgap-database-errors.schema.json). The SQL record holds H2's code, as H2 stands in for every
// database, so only H2's rows are read; the other databases' rows wait for a real database standing in.
final class DatabaseErrors {

    private static final String STAND_IN = "H2";
    private static final Map<Integer, DatabaseErrorKind> KINDS = new HashMap<>();

    static {
        TableFile.rows(DatabaseErrors.class, "database-errors.json", "errors").stream()
                .filter(row -> STAND_IN.equals(row.get("database")))
                .forEach(row -> KINDS.put(((Number) row.get("code")).intValue(),
                        DatabaseErrorKind.of(Values.text(row, "kind", ""))));
    }

    private DatabaseErrors() {
    }

    static Optional<DatabaseErrorKind> kindOf(final int code) {
        return Optional.ofNullable(KINDS.get(code));
    }
}
