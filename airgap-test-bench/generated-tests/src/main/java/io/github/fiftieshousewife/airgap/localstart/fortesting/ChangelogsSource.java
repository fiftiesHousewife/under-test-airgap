package io.github.fiftieshousewife.airgap.localstart.fortesting;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Collection;
import java.util.Properties;
import javax.lang.model.element.Modifier;

// The Java source of AirgapChangelogs, beside the component written for testing: before the application starts,
// Liquibase runs each stand-in database's changelog fixture, airgap/<system>/changelog.sql on the test class path, on
// that database through airgap's driver, as the H2 it is, since Liquibase reads a database's own catalog, such as
// Oracle's ALL_TABLES, which the dialects don't stand in for; the fixture's SQL still passes the dialect's rules. The
// stand-in settings name each database as airgap.changelog.<system>=<its URL>; a fixture not yet written is passed
// over. The seed rows are left out when the system property airgap.seed-rows is false.
final class ChangelogsSource {

    static final String NAME = "AirgapChangelogs";
    static final String PREFIX = "airgap.changelog.";
    static final String SEED_PROPERTY = "airgap.seed-rows";
    private static final String ANALYTICS = "liquibase.analytics.enabled";
    private static final ClassName LIQUIBASE = ClassName.get("liquibase", "Liquibase");
    private static final ClassName RESOURCES = ClassName.get("liquibase.resource", "ClassLoaderResourceAccessor");
    private static final ClassName JDBC = ClassName.get("liquibase.database.jvm", "JdbcConnection");
    private static final ClassName H2 = ClassName.get("liquibase.database.core", "H2Database");
    private static final ClassName FAILED = ClassName.get("liquibase.exception", "LiquibaseException");

    private ChangelogsSource() {
    }

    // Whether a stand-in database has a changelog fixture for Liquibase to run before the application starts, by the
    // names of the settings that stand in for each system
    static boolean isNeeded(final Collection<String> standIns) {
        return standIns.stream().anyMatch(name -> name.startsWith(PREFIX));
    }

    static String of(final String javaPackage) {
        final ClassName self = ClassName.get(javaPackage, NAME);
        final TypeSpec type = TypeSpec.classBuilder(self).addModifiers(Modifier.FINAL)
                .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).build())
                .addMethod(migrated()).addMethod(migrate(self)).build();
        return ForTestingSource.written(javaPackage, type);
    }

    private static MethodSpec migrated() {
        return MethodSpec.methodBuilder("migrated").addModifiers(Modifier.STATIC)
                .addParameter(Properties.class, "standIns", Modifier.FINAL)
                .addComment("Liquibase sends what it ran to its makers unless told not to")
                .beginControlFlow("if ($T.getProperty($S) == null)", System.class, ANALYTICS)
                .addStatement("$T.setProperty($S, $S)", System.class, ANALYTICS, "false").endControlFlow()
                .beginControlFlow("for (final String name : standIns.stringPropertyNames())")
                .beginControlFlow("if (name.startsWith($S))", PREFIX)
                .addStatement("migrate(standIns.getProperty(name),$W$S + name.substring($S.length()) + $S)",
                        "airgap/", PREFIX, "/changelog.sql")
                .endControlFlow().endControlFlow().build();
    }

    private static MethodSpec migrate(final ClassName self) {
        return MethodSpec.methodBuilder("migrate").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .addParameter(String.class, "url", Modifier.FINAL).addParameter(String.class, "file", Modifier.FINAL)
                .beginControlFlow("if ($T.class.getClassLoader().getResource(file) == null)", self)
                .addStatement("return").endControlFlow()
                .beginControlFlow("try ($T connection = $T.getConnection(url))", Connection.class, DriverManager.class)
                .addStatement("final $T database = new $T()", H2, H2)
                .addStatement("database.setConnection(new $T(connection))", JDBC)
                .addStatement("new $T(file, new $T(), database)$Z.update($S.equals($T.getProperty($S)) ? $S : $S)",
                        LIQUIBASE, RESOURCES, "false", System.class, SEED_PROPERTY, "!" + SeedRows.CONTEXT, "")
                .nextControlFlow("catch ($T | $T failed)", SQLException.class, FAILED)
                .addStatement("throw new $T($S + file + $S + url, failed)", IllegalStateException.class,
                        "airgap: Liquibase couldn't run ", " on ")
                .endControlFlow().build();
    }
}
