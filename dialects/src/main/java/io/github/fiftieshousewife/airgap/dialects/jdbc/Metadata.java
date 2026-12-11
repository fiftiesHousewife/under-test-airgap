package io.github.fiftieshousewife.airgap.dialects.jdbc;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.calls.ProcedureRows;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

// A stand-in's metadata naming the database it stands in for, and the version its dialect gives, as the tools that
// choose what SQL to write by version read it (Hibernate writes OFFSET ... FETCH for Oracle from 12 on, ROWNUM before);
// and the driver as the application's own driver names itself (see DriverName), since applications check that too.
// Where there are procedures' stubs, getProcedures and getProcedureColumns answer from them (see ProcedureRows).
// The rest is H2's own, and all of it is H2's where the dialect names no database.
final class Metadata {

    private final Dialect dialect;
    private final DriverName driver;
    private final ProcedureRows procedures;

    Metadata(final Dialect dialect, final DriverName driver) {
        this.dialect = dialect;
        this.driver = driver;
        this.procedures = new ProcedureRows(dialect.getStubs(), dialect.getProduct());
    }

    Object naming(final Object metadata, final ClassLoader loader) throws ClassNotFoundException {
        if (dialect.getProduct() == null) {
            return metadata;
        }
        final Class<?> type = Class.forName("java.sql.DatabaseMetaData", false, loader);
        final Map<String, Object> answers = answers();
        return Proxy.newProxyInstance(loader, new Class<?>[] {type}, (ignoredProxy, method, arguments) -> {
            final String stubbed = procedures.sqlFor(method.getName(), arguments);
            if (stubbed != null) {
                return query(type.getMethod("getConnection").invoke(metadata), stubbed, loader);
            }
            return answers.containsKey(method.getName()) ? answers.get(method.getName())
                    : Calls.called(method, metadata, arguments);
        });
    }

    // H2's rows for the query, its statement closed with them
    private static Object query(final Object connection, final String sql, final ClassLoader loader)
            throws ReflectiveOperationException {
        final Object statement = Class.forName("java.sql.Connection", false, loader).getMethod("createStatement")
                .invoke(connection);
        final Class<?> statements = Class.forName("java.sql.Statement", false, loader);
        statements.getMethod("closeOnCompletion").invoke(statement);
        return statements.getMethod("executeQuery", String.class).invoke(statement, sql);
    }

    private Map<String, Object> answers() {
        final String[] version = (dialect.getVersion() + ".0").split("\\.");
        final Map<String, Object> answers = new HashMap<>(driver.answers());
        answers.put("getDatabaseProductName", dialect.getProduct());
        answers.put("getDatabaseProductVersion", dialect.getVersion());
        answers.put("getDatabaseMajorVersion", Integer.parseInt(version[0]));
        answers.put("getDatabaseMinorVersion", Integer.parseInt(version[1]));
        return answers;
    }
}
