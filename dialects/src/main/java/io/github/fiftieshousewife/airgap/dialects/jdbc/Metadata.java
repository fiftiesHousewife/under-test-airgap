package io.github.fiftieshousewife.airgap.dialects.jdbc;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

// A stand-in's metadata naming the database it stands in for, and the version its dialect gives, as the tools that
// choose what SQL to write by version read it (Hibernate writes OFFSET ... FETCH for Oracle from 12 on, ROWNUM before);
// and the driver as the application's own driver names itself (see DriverName), since applications check that too.
// The rest is H2's own, and all of it is H2's where the dialect names no database.
final class Metadata {

    private final Dialect dialect;
    private final DriverName driver;

    Metadata(final Dialect dialect, final DriverName driver) {
        this.dialect = dialect;
        this.driver = driver;
    }

    Object naming(final Object metadata, final ClassLoader loader) throws ClassNotFoundException {
        if (dialect.getProduct() == null) {
            return metadata;
        }
        final Class<?> type = Class.forName("java.sql.DatabaseMetaData", false, loader);
        final Map<String, Object> answers = answers();
        return Proxy.newProxyInstance(loader, new Class<?>[] {type}, (proxy, method, arguments) ->
                answers.containsKey(method.getName()) ? answers.get(method.getName())
                        : Calls.called(method, metadata, arguments));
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
