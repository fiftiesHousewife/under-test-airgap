# Run on each new stand-in database: what Oracle has and H2's Oracle mode lacks. Each statement ends with a line
# holding only /. Each function is a method of OracleFunctions, which names only java.base types.
CREATE ALIAS IF NOT EXISTS TO_NUMBER FOR 'io.github.fiftieshousewife.airgap.dialects.functions.OracleFunctions.toNumber'
/
CREATE ALIAS IF NOT EXISTS MONTHS_BETWEEN FOR 'io.github.fiftieshousewife.airgap.dialects.functions.OracleFunctions.monthsBetween'
/
CREATE ALIAS IF NOT EXISTS SYS_CONTEXT FOR 'io.github.fiftieshousewife.airgap.dialects.functions.OracleFunctions.sysContext'
/
# DATABASE_PROPERTIES, which Hibernate's Oracle dialect reads at start: the database's character sets and its
# strings' greatest size, as a 19c database is made by default.
CREATE VIEW IF NOT EXISTS DATABASE_PROPERTIES(PROPERTY_NAME, PROPERTY_VALUE, DESCRIPTION) AS
SELECT * FROM (VALUES ('NLS_CHARACTERSET', 'AL32UTF8', 'Character set'),
    ('NLS_NCHAR_CHARACTERSET', 'AL16UTF16', 'NCHAR Character set'),
    ('MAX_STRING_SIZE', 'STANDARD', 'Maximum size of a VARCHAR2 column'))
/
