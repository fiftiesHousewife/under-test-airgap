package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.Row;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Builder;

// A repository of the lending API served over its H2 tables, as a framework serves an interface it is given: findById
// a query of the row by its id, save an INSERT whose generated key is the row's id, then the row found by it,
// deleteById a DELETE of the row by its id. Each
// statement is run as written to the SQL record, as the agent records what an application sends, its names plain as
// the application writes them; a statement the database rejects is recorded as failed, and thrown as a DataFailure
@Builder
@SuppressFBWarnings(value = "SQL_PREPARED_STATEMENT_GENERATED_FROM_NONCONSTANT_STRING",
        justification = "Statements built with Sql from the API's own table and column names")
final class TableRepositories implements InvocationHandler {

    private final String table;
    private final Function<Map<String, Object>, Object> rows;
    private final LendingTables tables;
    private final LendingRecord record;

    <R> R as(final Class<R> repository) {
        return repository.cast(Proxy.newProxyInstance(repository.getClassLoader(), new Class<?>[] {repository}, this));
    }

    @Override
    @SuppressWarnings("PMD.ArrayAsParameterObject") // the arguments a proxy's method is called with
    public Object invoke(final Object proxy, final Method method, final Object[] arguments) {
        try {
            return called(method.getName(), arguments[0]);
        } catch (IOException unwritten) {
            throw new UncheckedIOException(unwritten);
        }
    }

    private Object called(final String method, final Object argument) throws IOException {
        return switch (method) {
            case "findById" -> found(argument);
            case "save" -> saved((Row) argument);
            case "deleteById" -> deleted(argument);
            default -> throw new UnsupportedOperationException(method);
        };
    }

    private Optional<Object> found(final Object id) throws IOException {
        final String select = Sql.of("SELECT * FROM {} WHERE ID = ?", plain(table)).toString();
        try {
            final List<Map<String, Object>> found = tables.query(select, table, List.of(id));
            record.query(select, List.of(id), found);
            return found.stream().findFirst().map(rows);
        } catch (SQLException rejected) {
            record.failed(select, List.of(id), rejected.getErrorCode());
            throw new DataFailure(rejected);
        }
    }

    private Object saved(final Row row) throws IOException {
        final List<String> names = new ArrayList<>(row.columns().keySet());
        final List<Object> values = new ArrayList<>(row.columns().values());
        final String insert = Sql.of("INSERT INTO {} ({}) VALUES ({})", plain(table), Sql.joined(", ", names.stream()
                .map(TableRepositories::plain).collect(Collectors.toList())), Sql.joined(", ", names.stream()
                .map(ignored -> Sql.of("?")).collect(Collectors.toList()))).toString();
        try {
            final long id = tables.insert(insert, values);
            record.insert(insert, values, id);
            return found(id).orElseThrow();
        } catch (SQLException rejected) {
            record.failed(insert, values, rejected.getErrorCode());
            throw new DataFailure(rejected);
        }
    }

    private Object deleted(final Object id) throws IOException {
        final String delete = Sql.of("DELETE FROM {} WHERE ID = ?", plain(table)).toString();
        try {
            record.update(delete, List.of(id), tables.update(delete, List.of(id)));
            return null;
        } catch (SQLException rejected) {
            record.failed(delete, List.of(id), rejected.getErrorCode());
            throw new DataFailure(rejected);
        }
    }

    private static Sql plain(final String name) {
        return Sql.plain(name.toUpperCase(Locale.ROOT));
    }

    // A statement the database rejected, as a framework's data access exception carries it
    static final class DataFailure extends RuntimeException {

        private static final long serialVersionUID = 1L;

        DataFailure(final SQLException cause) {
            super(cause.getMessage(), cause);
        }
    }
}
