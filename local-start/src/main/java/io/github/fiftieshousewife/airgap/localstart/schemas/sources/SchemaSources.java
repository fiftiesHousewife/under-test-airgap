package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Whether an application makes its own database schema, told before its first start from the files it reads:
 * Liquibase's changelogs (db/changelog, or any file that is one), Flyway's migrations (db/migration), Spring's
 * spring.sql.init.mode=always, or Hibernate making or updating tables (ddl-auto or hibernate.hbm2ddl.auto of create,
 * create-drop or update). An application that does none of these expects a schema its database already has, which
 * local start has to infer or a person has to keep.
 */
public final class SchemaSources {

    private static final Pattern HIBERNATE = Pattern.compile(
            "(?:ddl-auto|hbm2ddl\\.auto)[^\\n]{0,24}?\\b(create-drop|create|update)\\b");
    private static final Pattern SQL_INIT = Pattern.compile("(?:sql\\.init\\.mode|initialization-mode)\\W{0,4}always");
    private static final Pattern CHANGELOG = Pattern.compile("<databaseChangeLog\\b|^databaseChangeLog:",
            Pattern.MULTILINE);
    private static final String CHANGELOGS = "db/changelog/";
    private static final String MIGRATIONS = "db/migration/";

    private SchemaSources() {
    }

    /**
     * @param name a file's path on the class path
     * @return whether it may say how the schema is made: a settings file, a changelog or a migration
     */
    public static boolean wants(final String name) {
        return isSettings(name) || name.contains(CHANGELOGS) || name.contains(MIGRATIONS);
    }

    private static boolean isSettings(final String name) {
        return name.endsWith(".properties") || name.endsWith(".yml") || name.endsWith(".yaml") || name.endsWith(".xml");
    }

    /**
     * @param resources the files read
     * @param profiles the start's Spring profiles, so a profile's settings count only when it is active
     * @return each way the application makes its schema, with the file that says so; empty if it makes none
     */
    public static Set<String> of(final List<Resource> resources, final Profiles profiles) {
        final Set<String> found = new LinkedHashSet<>();
        resources.stream().filter(resource -> profiles.counts(resource.getName()))
                .forEach(resource -> found.addAll(inFile(resource)));
        return found;
    }

    private static Set<String> inFile(final Resource resource) {
        final Set<String> found = inFolders(resource.getName());
        final Matcher hibernate = HIBERNATE.matcher(resource.getText());
        if (hibernate.find()) {
            found.add("Hibernate, which makes tables with " + hibernate.group(1) + " (" + resource.getName() + ")");
        }
        if (SQL_INIT.matcher(resource.getText()).find()) {
            found.add("Spring's spring.sql.init.mode=always (" + resource.getName() + ")");
        }
        if (!resource.getName().contains(CHANGELOGS) && CHANGELOG.matcher(resource.getText()).find()) {
            found.add("Liquibase's changelog " + resource.getName());
        }
        return found;
    }

    // Liquibase's or Flyway's, by the folder the file is in
    private static Set<String> inFolders(final String name) {
        final Set<String> found = new LinkedHashSet<>();
        if (name.contains(CHANGELOGS)) {
            found.add("Liquibase's changelogs (" + CHANGELOGS + ")");
        }
        if (name.contains(MIGRATIONS) && name.endsWith(".sql")) {
            found.add("Flyway's migrations (" + MIGRATIONS + ")");
        }
        return found;
    }

    /**
     * @param found each way the application makes its schema
     * @param mapped the tables its ORM mappings name
     * @return what the loop says of it before the first start
     */
    public static String verdict(final Set<String> found, final List<MappedTable> mapped) {
        final String mappings = mapped.isEmpty() ? "" : "; its mapping files name " + mapped.stream()
                .map(MappedTable::getName).distinct().count() + " tables, read"
                + " for a schema the loop infers";
        return found.isEmpty() ? "before launch 1: the application makes no schema of its own that the loop can see (no"
                + " Liquibase, Flyway, spring.sql.init or Hibernate making tables), so a database it reaches needs a"
                + " schema inferred (\"schema\": \"infer\") or kept in testing/airgap-schemas/" + mappings
                : "before launch 1: the application makes its own schema: " + String.join(", ", found) + mappings;
    }
}
