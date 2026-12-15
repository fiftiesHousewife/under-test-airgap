package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import static io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.TableColumns.nameOf;

import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Catalog;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// The tables of a stand-in's schema, by name in any case, and a lookup's conditions on them as SQL
final class SchemaTables {

    private final Map<String, Table> tables = new HashMap<>();

    SchemaTables(final Catalog catalog) {
        catalog.tables().forEach(table -> tables.put(table.getName().toLowerCase(Locale.ROOT), table));
    }

    // The lookup's conditions, as SQL: each column of the row equal to its value, or NULL, and each joined column one
    // of the values of the other table's rows that meet the conditions on them
    List<Sql> met(final Table table, final RowConditions conditions) throws SQLException {
        final List<Sql> met = new ArrayList<>();
        conditions.getOwn().forEach((name, value) -> met.add(TableColumns.equal(table, name, value)));
        for (final JoinedRow joined : conditions.getJoined()) {
            final Table other = table(joined.getTable());
            final List<Sql> onOther = new ArrayList<>();
            joined.getConditions().forEach((name, value) -> onOther.add(TableColumns.equal(other, name, value)));
            met.add(Sql.of("{} IN (SELECT {} FROM {} WHERE {})", Sql.name(nameOf(table, joined.getColumn())),
                    Sql.name(nameOf(other, joined.getRefersTo())), Sql.name(other.getName()),
                    Sql.joined(" AND ", onOther)));
        }
        return met;
    }

    // The table of the stand-in's schema, by its name in any case; one not in it, as in another schema, can't be read
    Table table(final String name) throws SQLException {
        final Table table = tables.get(name.toLowerCase(Locale.ROOT));
        if (table == null) {
            throw new SQLException(String.format(Locale.ROOT, "No table %s in the stand-in's schema", name));
        }
        return table;
    }
}
