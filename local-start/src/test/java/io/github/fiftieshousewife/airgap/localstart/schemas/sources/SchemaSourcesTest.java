package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

// Before the first start, the loop says whether the application makes its own schema: Liquibase's changelogs,
// Flyway's migrations, spring.sql.init.mode=always, or Hibernate making tables, in properties, YAML or Spring's XML;
// and otherwise that its database needs a schema inferred or kept.
class SchemaSourcesTest {

    private static final Profiles NONE = Profiles.of(Collections.<String>emptyList(),
            Collections.<String, String>emptyMap(), Collections.<Resource>emptyList());

    @Test
    void saysHowTheApplicationMakesItsSchema() {
        final String makes = SchemaSources.verdict(SchemaSources.of(Arrays.asList(
                new Resource("db/changelog/db.changelog-master.yaml", "databaseChangeLog: []"),
                new Resource("db/migration/V1__init.sql", "CREATE TABLE t (id INT);"),
                new Resource("application.yml", "spring:\n  jpa:\n    hibernate:\n      ddl-auto: update\n"),
                new Resource("applicationContext.xml", "<prop key=\"hibernate.hbm2ddl.auto\">create</prop>"),
                new Resource("application.properties", "spring.sql.init.mode=always"),
                new Resource("config/liquibase/master.xml", "<?xml version=\"1.0\"?>\n<databaseChangeLog"
                        + " xmlns=\"x\">")),
                NONE), Collections.emptyList());
        assertThat(makes).isEqualTo("before launch 1: the application makes its own schema: Liquibase's changelogs"
                + " (db/changelog/), Flyway's migrations (db/migration/), Hibernate, which makes tables with update"
                + " (application.yml), Hibernate, which makes tables with create (applicationContext.xml), Spring's"
                + " spring.sql.init.mode=always (application.properties), Liquibase's changelog"
                + " config/liquibase/master.xml");
    }

    @Test
    void saysWhenItMakesNone() {
        final String none = SchemaSources.verdict(SchemaSources.of(Arrays.asList(
                new Resource("applicationContext.xml", "<prop key=\"hibernate.hbm2ddl.auto\">none</prop>"),
                new Resource("application.properties", "spring.jpa.hibernate.ddl-auto=validate")), NONE),
                Collections.singletonList(new MappedTable("orders", "Order.hbm.xml", Collections.emptyList())));
        assertAll(
                () -> assertThat(none).startsWith("before launch 1: the application makes no schema of its own")
                        .endsWith("; its mapping files name 1 tables, read for a schema the loop infers"),
                () -> assertThat(SchemaSources.wants("db/migration/V1__init.sql")).isTrue(),
                () -> assertThat(SchemaSources.wants("com/example/Order.class")).isFalse());
    }
}
