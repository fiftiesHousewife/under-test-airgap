package io.github.fiftieshousewife.airgap.testbench.explore.lending.shared;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

// A test API's tables, in an H2 database in memory made from a script, lending.sql unless another is named, with the
// foreign keys a real application's schema has, so rows the explorer makes with SQL are rows the API finds
@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD",
    "SQL_PREPARED_STATEMENT_GENERATED_FROM_NONCONSTANT_STRING", "SQL_INJECTION_JDBC"},
        justification = "An H2 database in memory, made for the test; statements built with Sql from the API's names")
public final class LendingTables {

    private static final AtomicInteger MADE = new AtomicInteger();
    private final String name;
    private final Connection connection;

    public LendingTables() throws SQLException {
        this("lending/lending.sql");
    }

    // Made from the script under the explorer's test resources, as lendingapi/lendingapi.sql
    public LendingTables(final String script) throws SQLException {
        this.name = String.format(Locale.ROOT, "lending%d", MADE.incrementAndGet());
        this.connection = DriverManager.getConnection(String.format(Locale.ROOT, "jdbc:h2:mem:%s;MODE=PostgreSQL;"
                + "DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;INIT=RUNSCRIPT FROM 'classpath:io/github/fiftieshousewife/"
                + "airgap/testbench/explore/%s'", name, script), "sa", "");
    }

    // The database's name in memory, by which an H2 server serves it
    public String databaseName() {
        return name;
    }

    public long insert(final String table, final Map<String, Object> columns) throws SQLException {
        final List<String> names = new ArrayList<>(columns.keySet());
        final Sql sql = Sql.of("INSERT INTO {} ({}) VALUES ({})", Sql.name(table), Sql.joined(", ", names.stream()
                .map(Sql::name).collect(Collectors.toList())), Sql.joined(", ", names.stream()
                .map(ignored -> Sql.of("?")).collect(Collectors.toList())));
        return insert(sql.toString(), names.stream()
                .map(columns::get)
                .collect(Collectors.toList()));
    }

    // The key an INSERT of the values, bound in order, generated
    public long insert(final String sql, final List<?> values) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int at = 0; at < values.size(); at++) {
                insert.setObject(at + 1, values.get(at));
            }
            insert.executeUpdate();
            try (ResultSet keys = insert.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    // Each row whose column holds the value, its columns named table.column as the agent's record names them
    public List<Map<String, Object>> found(final String table, final String column, final Object value)
            throws SQLException {
        return query(Sql.of("SELECT * FROM {} WHERE CAST({} AS VARCHAR) = ?", Sql.name(table), Sql.name(column))
                .toString(), table, value);
    }

    // Each row a query of one value found, its columns named as the table's
    public List<Map<String, Object>> query(final String sql, final String table, final Object value)
            throws SQLException {
        return query(sql, table, List.of(value));
    }

    // The count of rows an UPDATE of the values, bound in order, changed
    public int update(final String sql, final List<?> values) throws SQLException {
        try (PreparedStatement update = connection.prepareStatement(sql)) {
            for (int at = 0; at < values.size(); at++) {
                update.setString(at + 1, String.valueOf(values.get(at)));
            }
            return update.executeUpdate();
        }
    }

    // Each row a query of the values, bound in order, found
    public List<Map<String, Object>> query(final String sql, final String table, final List<?> values)
            throws SQLException {
        final List<Map<String, Object>> rows = new ArrayList<>();
        try (PreparedStatement select = connection.prepareStatement(sql)) {
            for (int at = 0; at < values.size(); at++) {
                select.setString(at + 1, String.valueOf(values.get(at)));
            }
            try (ResultSet found = select.executeQuery()) {
                while (found.next()) {
                    rows.add(row(table, found));
                }
            }
        }
        return rows;
    }

    public int delete(final String table, final long id) throws SQLException {
        try (PreparedStatement delete = connection.prepareStatement(Sql.of("DELETE FROM {} WHERE {} = ?",
                Sql.name(table), Sql.name("id")).toString())) {
            delete.setLong(1, id);
            return delete.executeUpdate();
        }
    }

    // The row's column set to the value, the row found by its id
    public int set(final String table, final long id, final Map.Entry<String, Object> column) throws SQLException {
        try (PreparedStatement update = connection.prepareStatement(Sql.of("UPDATE {} SET {} = ? WHERE {} = ?",
                Sql.name(table), Sql.name(column.getKey()), Sql.name("id")).toString())) {
            update.setObject(1, column.getValue());
            update.setLong(2, id);
            return update.executeUpdate();
        }
    }

    private static Map<String, Object> row(final String table, final ResultSet found) throws SQLException {
        final Map<String, Object> row = new LinkedHashMap<>();
        for (int at = 1; at <= found.getMetaData().getColumnCount(); at++) {
            row.put(String.format(Locale.ROOT, "%s.%s", table, found.getMetaData().getColumnName(at)),
                    found.getObject(at));
        }
        return row;
    }
}
