# Run on each new stand-in database: what Postgres has and H2 lacks. Each statement ends with a line holding only /.
CREATE ALIAS IF NOT EXISTS SETVAL AS $$
long setval(java.sql.Connection connection, String name, long value, boolean called) throws java.sql.SQLException {
    long next = called ? value + 1 : value;
    String sequence = name.toLowerCase();
    try (java.sql.Statement statement = connection.createStatement()) {
        java.sql.ResultSet found = statement.executeQuery("SELECT COUNT(*) FROM INFORMATION_SCHEMA.SEQUENCES"
                + " WHERE SEQUENCE_NAME = '" + sequence.replace("'", "''") + "'");
        found.next();
        if (found.getInt(1) > 0) {
            statement.execute("ALTER SEQUENCE " + sequence + " RESTART WITH " + next);
        } else if (sequence.endsWith("_seq")) {
            String tableAndColumn = sequence.substring(0, sequence.length() - 4);
            int split = tableAndColumn.lastIndexOf('_');
            statement.execute("ALTER TABLE " + tableAndColumn.substring(0, split) + " ALTER COLUMN "
                    + tableAndColumn.substring(split + 1) + " RESTART WITH " + next);
        }
    }
    return value;
}
$$
/
CREATE ALIAS IF NOT EXISTS UUID_GENERATE_V4 FOR 'java.util.UUID.randomUUID'
/
CREATE VIEW IF NOT EXISTS PG_INDEXES(SCHEMANAME, TABLENAME, INDEXNAME, INDEXDEF) AS
SELECT LOWER(TABLE_SCHEMA), LOWER(TABLE_NAME), LOWER(INDEX_NAME), CAST(NULL AS VARCHAR)
FROM INFORMATION_SCHEMA.INDEXES
/
CREATE VIEW IF NOT EXISTS PG_SETTINGS(NAME, SETTING) AS SELECT CAST(NULL AS VARCHAR), CAST(NULL AS VARCHAR) WHERE FALSE
/
