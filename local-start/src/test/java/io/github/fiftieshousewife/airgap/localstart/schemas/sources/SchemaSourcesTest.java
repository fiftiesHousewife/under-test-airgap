package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

// Before the first start, the loop says whether the application makes its own schema: Liquibase's changelogs (not
// the examples in Liquibase's own jar),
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
                        + " xmlns=\"x\">"),
                new Resource("liquibase/examples/yaml/example-changelog.yaml", "databaseChangeLog:\n")),
                NONE), Collections.emptyList(), "Fineract");
        assertThat(makes).isEqualTo("[=] database tables: Fineract creates its own when it starts, with"
                + " Liquibase (2 files), Flyway, Hibernate (2 files), Spring");
    }

    @Test
    void saysWhenItMakesNone() {
        final String none = SchemaSources.verdict(SchemaSources.of(Arrays.asList(
                new Resource("applicationContext.xml", "<prop key=\"hibernate.hbm2ddl.auto\">none</prop>"),
                new Resource("application.properties", "spring.jpa.hibernate.ddl-auto=validate")), NONE),
                Collections.singletonList(new MappedTable("orders", "Order.hbm.xml", Collections.emptyList())),
                "the application");
        assertAll(
                () -> assertThat(none).startsWith("[!] database tables: the application doesn't create its own")
                        .endsWith("; its Hibernate and JPA mappings name 1 tables"),
                () -> assertThat(SchemaSources.wants("db/migration/V1__init.sql")).isTrue(),
                () -> assertThat(SchemaSources.wants("com/example/Order.class")).isFalse());
    }
}
