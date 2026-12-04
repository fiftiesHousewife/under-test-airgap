package io.github.fiftieshousewife.airgap.dialects.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

// A connection that reads each statement as one of jOOQ's dialects and writes it as H2's, through jOOQ's parsing
// connection, from the application's class path: DSL.using(connection, H2, new Settings().withParseDialect(from))
// .parsingConnection(). Reached by reflection, since this module is built without jOOQ.
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "What jOOQ throws is thrown as it is, whatever it is")
final class Translating {

    private Translating() {
    }

    static Object from(final String dialect, final Object connection, final ClassLoader loader) throws Exception {
        final Class<?> dialects = Class.forName("org.jooq.SQLDialect", true, loader);
        final Class<?> settingsType = Class.forName("org.jooq.conf.Settings", true, loader);
        final Object settings = settingsType.getMethod("withParseDialect", dialects)
                .invoke(settingsType.getConstructor().newInstance(), named(dialects, dialect));
        final Object context = Class.forName("org.jooq.impl.DSL", true, loader)
                .getMethod("using", Class.forName("java.sql.Connection", false, loader), dialects, settingsType)
                .invoke(null, connection, named(dialects, "H2"), settings);
        return context.getClass().getMethod("parsingConnection").invoke(context);
    }

    private static Object named(final Class<?> dialects, final String name) throws Exception {
        return dialects.getMethod("valueOf", String.class).invoke(null, name);
    }
}
