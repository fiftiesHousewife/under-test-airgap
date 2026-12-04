# Run on each new stand-in database: what Oracle has and H2's Oracle mode lacks. Each statement ends with a line
# holding only /. Each function is a method of OracleFunctions, which names only java.base types.
CREATE ALIAS IF NOT EXISTS TO_NUMBER FOR 'io.github.fiftieshousewife.airgap.dialects.functions.OracleFunctions.toNumber'
/
CREATE ALIAS IF NOT EXISTS MONTHS_BETWEEN FOR 'io.github.fiftieshousewife.airgap.dialects.functions.OracleFunctions.monthsBetween'
/
