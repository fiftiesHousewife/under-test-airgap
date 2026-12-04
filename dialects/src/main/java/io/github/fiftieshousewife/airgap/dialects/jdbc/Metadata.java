package io.github.fiftieshousewife.airgap.dialects.jdbc;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import java.lang.reflect.Proxy;

// A stand-in's metadata naming the database it stands in for, and the version its dialect gives, as the tools that
// choose what SQL to write by version read it (Hibernate writes OFFSET ... FETCH for Oracle from 12 on, ROWNUM before);
// the rest is H2's own.
final class Metadata {

    private Metadata() {
    }

    static Object naming(final Dialect dialect, final Object metadata, final ClassLoader loader)
            throws ClassNotFoundException {
        final Class<?> type = Class.forName("java.sql.DatabaseMetaData", false, loader);
        final String[] version = (dialect.getVersion() + ".0").split("\\.");
        return Proxy.newProxyInstance(loader, new Class<?>[] {type}, (proxy, method, arguments) -> {
            switch (method.getName()) {
                case "getDatabaseProductName":
                    return dialect.getProduct();
                case "getDatabaseProductVersion":
                    return dialect.getVersion();
                case "getDatabaseMajorVersion":
                    return Integer.parseInt(version[0]);
                case "getDatabaseMinorVersion":
                    return Integer.parseInt(version[1]);
                default:
                    return Calls.called(method, metadata, arguments);
            }
        });
    }
}
