package io.github.fiftieshousewife.airgap.dialects.calls;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import lombok.Value;

/**
 * The query H2 answers {@code getProcedures} and {@code getProcedureColumns} with, from the stubs, shaped as the
 * application's driver answers them: on Oracle a package as the catalog and a cursor as {@code OTHER} named
 * {@code REF CURSOR}; on SQL Server and Sybase each parameter named with its {@code @}, after an {@code @RETURN_VALUE}
 * every procedure has. A function's return value, where a case gives a status or rows into {@code return}, comes
 * first, at position 0.
 */
@SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The stubs, read once and never changed")
public final class ProcedureRows {

    private static final String NAME = "VARCHAR(128)";
    private static final String SMALL = "SMALLINT";
    private static final String NUMBER = "INTEGER";
    private static final List<String[]> PROCEDURES = typed("PROCEDURE_CAT", NAME, "PROCEDURE_SCHEM", NAME,
            "PROCEDURE_NAME", NAME, "RESERVED1", NAME, "RESERVED2", NAME, "RESERVED3", NAME, "REMARKS", NAME,
            "PROCEDURE_TYPE", SMALL, "SPECIFIC_NAME", NAME);
    private static final List<String[]> COLUMNS = typed("PROCEDURE_CAT", NAME, "PROCEDURE_SCHEM", NAME,
            "PROCEDURE_NAME", NAME, "COLUMN_NAME", NAME, "COLUMN_TYPE", SMALL, "DATA_TYPE", NUMBER, "TYPE_NAME", NAME,
            "PRECISION", NUMBER, "LENGTH", NUMBER, "SCALE", SMALL, "RADIX", SMALL, "NULLABLE", SMALL, "REMARKS", NAME,
            "COLUMN_DEF", NAME, "SQL_DATA_TYPE", NUMBER, "SQL_DATETIME_SUB", NUMBER, "CHAR_OCTET_LENGTH", NUMBER,
            "ORDINAL_POSITION", NUMBER, "IS_NULLABLE", NAME, "SPECIFIC_NAME", NAME);
    private static final String RETURN = "return";
    private static final List<String> DIRECTIONS = Arrays.asList("", "in", "inout", "", "out");

    private final Stubs stubs;
    private final boolean oracle;
    private final boolean transactSql;

    /**
     * @param stubs the procedures' stubs
     * @param product the name of the database the dialect stands in for, as its metadata gives it
     */
    public ProcedureRows(final Stubs stubs, final String product) {
        this.stubs = stubs;
        this.oracle = "Oracle".equals(product);
        this.transactSql = "Microsoft SQL Server".equals(product) || "Adaptive Server Enterprise".equals(product);
    }

    private static List<String[]> typed(final String... namesAndTypes) {
        final List<String[]> columns = new ArrayList<>();
        for (int at = 0; at < namesAndTypes.length; at += 2) {
            columns.add(new String[] {namesAndTypes[at], namesAndTypes[at + 1]});
        }
        return columns;
    }

    /**
     * @param method the name of the metadata method called
     * @param arguments the catalog, schema pattern and procedure pattern it was given, and for
     *     {@code getProcedureColumns} a column pattern
     * @return the query answering it from the stubs; null for any other method, or where there are no stubs
     */
    public String sqlFor(final String method, final Object... arguments) {
        if (stubs.isEmpty()) {
            return null;
        }
        if ("getProcedures".equals(method)) {
            return RowsSql.of(rows(PROCEDURES, arguments, false));
        }
        return "getProcedureColumns".equals(method) ? RowsSql.of(rows(COLUMNS, arguments, true)) : null;
    }

    private Answer rows(final List<String[]> columns, final Object[] arguments, final boolean eachParameter) {
        final Answer answer = Answer.withColumns(columns);
        for (final Stub stub : stubs.all()) {
            final ProcedureNames names = ProcedureNames.of(stub.getProcedure(), oracle);
            if (names.matches(arguments)) {
                rowsOf(stub, names, eachParameter ? arguments : null).forEach(answer::addRow);
            }
        }
        return answer;
    }

    // The procedure's own row, or with getProcedureColumns's arguments a row for each parameter its pattern matches
    private List<List<String>> rowsOf(final Stub stub, final ProcedureNames names, final Object[] columnArguments) {
        if (columnArguments == null) {
            return Collections.singletonList(row(names.row(), null, null, null, null, functionType(stub), null));
        }
        return parameterRows(stub, names, (String) columnArguments[3]);
    }

    private List<List<String>> parameterRows(final Stub stub, final ProcedureNames names, final String pattern) {
        final List<List<String>> rows = new ArrayList<>();
        returnOf(stub).ifPresent(returned -> rows.add(parameterRow(names, returned, 0)));
        for (int at = 0; at < stub.getParameters().size(); at++) {
            final String[] parameter = stub.getParameters().get(at);
            final String type = parameter.length > 2 ? parameter[2] : null;
            rows.add(parameterRow(names, new Parameter(named(parameter[0]), parameter[1], type), at + 1));
        }
        rows.removeIf(row -> pattern != null && !ProcedureNames.like(pattern, row.get(3)));
        return rows;
    }

    // The return value's row a SQL Server procedure or a function has, before its parameters'
    private Optional<Parameter> returnOf(final Stub stub) {
        if (transactSql) {
            return Optional.of(new Parameter("@RETURN_VALUE", RETURN, "int"));
        }
        return stub.isFunction() ? Optional.of(new Parameter(null, RETURN, returnType(stub))) : Optional.empty();
    }

    private List<String> parameterRow(final ProcedureNames names, final Parameter parameter, final int position) {
        final String type = parameter.getType();
        final String typeName = oracle && ProcedureTypes.isCursor(type) ? "REF CURSOR" : typeName(type);
        final String direction = String.valueOf(RETURN.equals(parameter.getDirection()) ? 5
                : DIRECTIONS.indexOf(parameter.getDirection()));
        return row(names.row(), parameter.getName(), direction, String.valueOf(ProcedureTypes.codeOf(type)), typeName,
                null, null, null, null, "1", null, null, null, null, null, String.valueOf(position), "YES", null);
    }

    private static List<String> row(final List<String> start, final String... rest) {
        final List<String> row = new ArrayList<>(start);
        Collections.addAll(row, rest);
        return row;
    }

    private String named(final String name) {
        return transactSql && !name.startsWith("@") ? "@" + name : name;
    }

    private static String typeName(final String type) {
        return type == null ? null : ProcedureTypes.baseOf(type).toUpperCase(Locale.ROOT);
    }

    private static String functionType(final Stub stub) {
        return stub.isFunction() ? "2" : "1";
    }

    private static String returnType(final Stub stub) {
        return stub.returnsCursor() ? "ref cursor" : "number";
    }

    @Value
    private static class Parameter {
        String name;
        String direction;
        String type;
    }
}
