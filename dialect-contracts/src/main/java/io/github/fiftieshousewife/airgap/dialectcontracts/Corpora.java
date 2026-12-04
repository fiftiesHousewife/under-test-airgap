package io.github.fiftieshousewife.airgap.dialectcontracts;

import java.io.File;
import java.util.Arrays;
import java.util.List;

/**
 * The corpora the dialect flippers are held to. Fineract's tenant changelogs (corpora/fineract, Apache 2.0, with its
 * licence and notice), run as Fineract runs them for a new tenant: first with its initial_switch context, then
 * without, each time with the contexts it always gives, postgresql among them; with the one skip Fineract needs of
 * its own, a PL/pgSQL backfill. Spring Batch's and Quartz's schemas for Postgres, Oracle, SQL Server and Sybase,
 * read from their jars.
 */
public final class Corpora {

    private static final String ORACLE = "oracle";
    private static final String SQL_SERVER = "sqlserver";
    private static final String SYBASE = "sybase";
    private static final String FINERACT_CONTEXTS = "tenant_db,custom_changelog,default,postgresql";

    private Corpora() {
    }

    /**
     * @param folder the folder of vendored corpora
     * @return every corpus
     */
    public static List<Corpus> all(final File folder) {
        final File fineract = new File(folder, "fineract");
        return Arrays.asList(
                LiquibaseCorpus.builder().name("fineract").folder(fineract)
                        .changelog("airgap-tenant-changelog.xml")
                        .rules(new File(fineract, "airgap-dialects/postgresql"))
                        .run(FINERACT_CONTEXTS + ",initial_switch").run(FINERACT_CONTEXTS).build(),
                new ScriptCorpus("spring_batch", "org/springframework/batch/core/schema-postgresql.sql"),
                new ScriptCorpus("quartz", "org/quartz/impl/jdbcjobstore/tables_postgres.sql"),
                new ScriptCorpus("spring_batch_oracle", "org/springframework/batch/core/schema-oracle.sql", ORACLE),
                new ScriptCorpus("quartz_oracle", "org/quartz/impl/jdbcjobstore/tables_oracle.sql", ORACLE),
                new ScriptCorpus("spring_batch_sqlserver", "org/springframework/batch/core/schema-sqlserver.sql",
                        SQL_SERVER),
                new ScriptCorpus("quartz_sqlserver", "org/quartz/impl/jdbcjobstore/tables_sqlServer.sql", SQL_SERVER),
                new ScriptCorpus("spring_batch_sybase", "org/springframework/batch/core/schema-sybase.sql", SYBASE),
                new ScriptCorpus("quartz_sybase", "org/quartz/impl/jdbcjobstore/tables_sybase.sql", SYBASE));
    }
}
