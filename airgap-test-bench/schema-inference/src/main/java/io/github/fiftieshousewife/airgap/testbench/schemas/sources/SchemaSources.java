package io.github.fiftieshousewife.airgap.testbench.schemas.sources;

import io.github.fiftieshousewife.airgap.testbench.classpath.Resource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Whether an application makes its own database schema, told before its first start from the files it reads:
 * Liquibase's changelogs (db/changelog, or any file that is one), Flyway's migrations (db/migration), Spring's
 * spring.sql.init.mode=always, or Hibernate making or updating tables (ddl-auto or hibernate.hbm2ddl.auto of create,
 * create-drop or update). An application that does none of these expects a schema its database already has, which
 * the test bench has to infer or a person has to keep.
 */
public final class SchemaSources {

    private static final Pattern HIBERNATE = Pattern.compile(
            "(?:ddl-auto|hbm2ddl\\.auto)[^\\n]{0,24}?\\b(create-drop|create|update)\\b");
    private static final Pattern SQL_INIT = Pattern.compile("(?:sql\\.init\\.mode|initialization-mode)\\W{0,4}always");
    private static final Pattern CHANGELOG = Pattern.compile("<databaseChangeLog\\b|^databaseChangeLog:",
            Pattern.MULTILINE);
    private static final String CHANGELOGS = "db/changelog/";
    private static final String MIGRATIONS = "db/migration/";
    private static final String LIQUIBASES_OWN = "liquibase/";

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
    public static List<SchemaMaker> of(final List<Resource> resources, final Profiles profiles) {
        final Set<SchemaMaker> found = new LinkedHashSet<>();
        resources.stream().filter(resource -> profiles.counts(resource.getName()))
                .forEach(resource -> found.addAll(inFile(resource)));
        return new ArrayList<>(found);
    }

    private static Set<SchemaMaker> inFile(final Resource resource) {
        final Set<SchemaMaker> found = inFolders(resource.getName());
        final Matcher hibernate = HIBERNATE.matcher(resource.getText());
        if (hibernate.find()) {
            found.add(new SchemaMaker("Hibernate", "Hibernate, which makes tables with " + hibernate.group(1) + " ("
                    + resource.getName() + ")"));
        }
        if (SQL_INIT.matcher(resource.getText()).find()) {
            found.add(new SchemaMaker("Spring", "Spring's spring.sql.init.mode=always (" + resource.getName() + ")"));
        }
        if (isChangelogElsewhere(resource)) {
            found.add(new SchemaMaker("Liquibase", "Liquibase's changelog " + resource.getName()));
        }
        return found;
    }

    // A changelog outside db/changelog, but not one of the examples inside Liquibase's own jar
    private static boolean isChangelogElsewhere(final Resource resource) {
        return !resource.getName().contains(CHANGELOGS) && !resource.getName().startsWith(LIQUIBASES_OWN)
                && CHANGELOG.matcher(resource.getText()).find();
    }

    // Liquibase's or Flyway's, by the folder the file is in
    private static Set<SchemaMaker> inFolders(final String name) {
        final Set<SchemaMaker> found = new LinkedHashSet<>();
        if (name.contains(CHANGELOGS)) {
            found.add(new SchemaMaker("Liquibase", "Liquibase's changelogs (" + CHANGELOGS + ")"));
        }
        if (name.contains(MIGRATIONS) && name.endsWith(".sql")) {
            found.add(new SchemaMaker("Flyway", "Flyway's migrations (" + MIGRATIONS + ")"));
        }
        return found;
    }

    /**
     * @param found each way the application makes its schema
     * @param mapped the tables its ORM mappings name
     * @param application the application's name, such as Ledger
     * @return what the loop says of it before the first start, in a line: each tool, with how many of its files
     */
    public static String verdict(final List<SchemaMaker> found, final List<MappedTable> mapped,
            final String application) {
        final long tables = mapped.stream().map(MappedTable::getName).distinct().count();
        final String mappings = tables == 0 ? "" : "; its Hibernate and JPA mappings name " + tables + " tables";
        return found.isEmpty() ? "[!] database tables: " + application + " doesn't create its own, so give the database"
                + " \"schema\": \"infer\" or keep a schema in testing/airgap-schemas/" + mappings
                : "[=] database tables: " + application + " creates its own when it starts, with " + tools(found)
                        + mappings;
    }

    // Each tool once, in the order found, with how many of its files or settings when more than one:
    // Liquibase (2 files)
    private static String tools(final List<SchemaMaker> found) {
        final Map<String, Integer> counted = new LinkedHashMap<>();
        found.forEach(each -> counted.merge(each.getTool(), 1, Integer::sum));
        final StringJoiner joined = new StringJoiner(", ");
        counted.forEach((tool, times) -> joined.add(times > 1 ? tool + " (" + times + " files)" : tool));
        return joined.toString();
    }
}
