package io.github.fiftieshousewife.airgap.localstart.schemas;

/**
 * Writes an inferred schema as a Liquibase changelog in formatted SQL, for a team to review and commit as the start of
 * its database's migrations: a changeset for each schema and each table, each with the statement that undoes it,
 * the tables written as {@link SchemaDdl} writes them, and the made-up rows in a changeset of their own, marked for a
 * person to remove and given a context, {@value #ROWS_CONTEXT}, a run can leave out. Its text is also plain SQL, so
 * a database can be made from it with or without Liquibase.
 */
public final class SchemaChangelog {

    public static final String ROWS_CONTEXT = "airgap-made-up-rows";

    private static final String AUTHOR = "-- changeset airgap:";

    private SchemaChangelog() {
    }

    /**
     * @param schema the tables and columns inferred from the recorded SQL
     * @param dialect the database's dialect, such as mysql or postgresql
     * @param rows the rows written after the tables, as {@code INSERT}s, or empty
     * @return the changelog
     */
    public static String of(final InferredSchema schema, final String dialect, final String rows) {
        final StringBuilder log = new StringBuilder("-- liquibase formatted sql\n-- airgap-schema: dialect=")
                .append(dialect).append("\n-- Inferred by the airgap agent from the SQL the application was recorded")
                .append(" sending. Review each line marked airgap: before committing it\n-- ")
                .append(SchemaDdl.summary(schema)).append('\n');
        schema.getNotes().forEach(note -> log.append("-- ").append(note).append('\n'));
        SchemaDdl.schemasOf(schema).forEach(name -> log.append('\n').append(AUTHOR).append("schema-").append(name)
                        .append("\nCREATE SCHEMA IF NOT EXISTS ").append(name).append(";\n-- rollback DROP SCHEMA ")
                        .append(name).append(";\n"));
        schema.getSequences().forEach(name -> log.append('\n').append(AUTHOR).append("sequence-").append(name)
                .append('\n').append(SchemaDdl.sequence(name)).append("-- rollback DROP SEQUENCE ").append(name)
                .append(";\n"));
        schema.getTables().forEach(table -> {
            log.append('\n').append(AUTHOR).append(table.getName());
            SchemaDdl.table(log, table, dialect);
            log.append("-- rollback DROP TABLE ").append(table.getName()).append(";\n");
        });
        return rows.trim().isEmpty() ? log.toString() : log.append(rows(schema, rows)).toString();
    }

    private static String rows(final InferredSchema schema, final String rows) {
        final StringBuilder made = new StringBuilder("\n").append(AUTHOR).append("made-up-rows context:")
                .append(ROWS_CONTEXT).append("\n-- airgap: rows for the local start only; remove this changeset, or")
                .append(" leave its context out of every other run\n").append(rows.trim()).append('\n');
        schema.getTables().forEach(table -> made.append("-- rollback DELETE FROM ").append(table.getName())
                .append(";\n"));
        return made.toString();
    }
}
