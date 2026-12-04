package io.github.fiftieshousewife.airgap.dialects.jdbc;

import java.lang.reflect.Proxy;

// A stand-in's metadata naming the database it stands in for, and a version of it recent enough for the tools that
// check; the rest is H2's own.
final class Metadata {

    private static final String VERSION = "16.0";
    private static final int MAJOR = 16;

    private Metadata() {
    }

    static Object naming(final String database, final Object metadata, final ClassLoader loader)
            throws ClassNotFoundException {
        final Class<?> type = Class.forName("java.sql.DatabaseMetaData", false, loader);
        return Proxy.newProxyInstance(loader, new Class<?>[] {type}, (proxy, method, arguments) -> {
            switch (method.getName()) {
                case "getDatabaseProductName":
                    return database;
                case "getDatabaseProductVersion":
                    return VERSION;
                case "getDatabaseMajorVersion":
                    return MAJOR;
                case "getDatabaseMinorVersion":
                    return 0;
                default:
                    return Calls.called(method, metadata, arguments);
            }
        });
    }
}
