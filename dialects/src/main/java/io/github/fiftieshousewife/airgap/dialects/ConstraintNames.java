package io.github.fiftieshousewife.airgap.dialects;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A dialect whose database names a constraint itself (Postgres: <table>_<column>_key, _fkey, _pkey), dropped by that
// name: the DROP CONSTRAINT is given H2's name for the same constraint, quoted, or left as it is if H2 has none.
final class ConstraintNames {

    private static final Pattern DROP = Pattern.compile(
            "(?is)^\\s*ALTER\\s+TABLE\\s+(?:IF\\s+EXISTS\\s+)?([\\w.\"]+)\\s+DROP\\s+CONSTRAINT\\s+"
                    + "(?:IF\\s+EXISTS\\s+)?"
                    + "\"?(\\w+?)_(key|fkey|pkey)\"?(.*)$");

    private ConstraintNames() {
    }

    static String renamed(final String sql, final Lookups database) throws Exception {
        final Matcher drop = DROP.matcher(sql);
        if (!drop.matches()) {
            return sql;
        }
        final String table = drop.group(1).replace("\"", "");
        final String bare = table.substring(table.lastIndexOf('.') + 1);
        final String prefix = bare + "_";
        if (!drop.group(2).regionMatches(true, 0, prefix, 0, prefix.length())) {
            return sql;
        }
        final String kind = drop.group(3);
        final String own = database.constraintName(bare, drop.group(2).substring(bare.length() + 1),
                "pkey".equals(kind) ? "PRIMARY KEY" : "fkey".equals(kind) ? "FOREIGN KEY" : "UNIQUE");
        return own == null ? sql : "ALTER TABLE " + drop.group(1) + " DROP CONSTRAINT \"" + own + "\"" + drop.group(4);
    }
}
