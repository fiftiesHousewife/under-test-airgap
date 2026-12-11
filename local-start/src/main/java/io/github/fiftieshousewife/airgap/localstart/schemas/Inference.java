package io.github.fiftieshousewife.airgap.localstart.schemas;

import io.github.fiftieshousewife.airgap.localstart.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Sequences;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Reference;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.StatementReader;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.MappedColumn;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.MappedTable;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Infers the schema a database must have for an application, from the SQL the agent recorded it sending (see the
 * schema discovery plan), one statement at a time into one partial schema, as Namur's work did. In order: the tables
 * each statement names, but for those the application makes itself; the columns read by name from one table's
 * results, or by the name a result was given ({@code SELECT b.title AS title2_0_}, as Hibernate reads), in the order
 * read, since an application reads a row's columns in the order its table has them, mostly;
 * then each statement's columns and the evidence of their types, statements on fewer tables first, so a column named
 * without its table is placed where one-table statements put it; the columns read from several tables' results; and
 * last, keys, unnamed columns and joins (see {@link KeysAndJoins}). Never complete: a table no code names is never
 * found, and every guess is marked for a person to review.
 */
public final class Inference {

    private static final Set<String> WRITES = new HashSet<>(Arrays.asList("insert", "update", "delete", "merge"));

    private final Recorded recorded;
    private final Map<String, ReadStatement> reads = new LinkedHashMap<>();
    private final Set<String> made = new HashSet<>();
    private final Resolver resolver;

    private Inference(final Recorded recorded) {
        this.recorded = recorded;
        this.resolver = new Resolver(new InferredSchema(), made);
    }

    /**
     * @param recorded what the agent recorded
     * @return the schema inferred from it
     */
    public static InferredSchema of(final Recorded recorded) {
        return of(recorded, Collections.emptyList());
    }

    /**
     * @param recorded what the agent recorded
     * @param mapped the tables the application's ORM mapping files name, which come first, as the strongest evidence
     * @return the schema inferred from them
     */
    public static InferredSchema of(final Recorded recorded, final List<MappedTable> mapped) {
        final Inference inference = new Inference(recorded);
        mapped.forEach(inference::mapped);
        recorded.getStatements().forEach((id, statement) -> inference.read(id, statement.getSql()));
        inference.reads.forEach(inference::tables);
        inference.results(true);
        final StatementEvidence evidence = new StatementEvidence(recorded, inference.resolver);
        inference.reads.entrySet().stream().sorted(Comparator.comparingInt(read -> read.getValue().getTables().size()))
                .forEach(read -> evidence.add(read.getKey(), read.getValue()));
        inference.results(false);
        new KeysAndJoins(inference.reads, recorded, inference.resolver).find();
        inference.resolver.getSchema().addSequences(Sequences.in(recorded));
        inference.resolver.getSchema().leaveOut(inference.madeByTheApplication());
        return inference.resolver.getSchema();
    }

    // A table a statement creates, as a migration does, is the application's to make, even one its entities map
    private Set<String> madeByTheApplication() {
        final Set<String> made = new HashSet<>();
        reads.values().forEach(read -> read.getMade().forEach(name -> {
            made.add(name.toLowerCase(Locale.ROOT));
            made.add(name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT));
        }));
        return made;
    }

    // A mapped table, with its columns in the order mapped, each typed by its Java type, and its key; written to, since
    // a mapped entity is one the application may write
    private void mapped(final MappedTable mapped) {
        final InferredTable table = resolver.getSchema().table(mapped.getName());
        table.sentBy("its mapping, " + mapped.getSource());
        table.setWritten();
        mapped.getColumns().forEach(each -> mappedColumn(table.column(each.getName()), each));
    }

    private static void mappedColumn(final InferredColumn column, final MappedColumn mapped) {
        if (mapped.getJavaType() != null) {
            column.add(new Evidence(Evidence.MAPPED, SqlTypes.ofSetter("setObject(" + mapped.getJavaType() + ")"),
                    "its mapping"));
        }
        if (mapped.isKey()) {
            column.setKey("its mapping's id");
        }
        if (mapped.isIdentity()) {
            column.setIdentity();
        }
    }

    private void read(final String id, final String sql) {
        final ReadStatement read = StatementReader.read(sql);
        reads.put(id, read);
        made.addAll(read.getMade());
    }

    private void tables(final String id, final ReadStatement read) {
        final List<String> tables = read.getTables();
        tables.removeAll(made);
        tables.forEach(table -> resolver.getSchema().table(table).sentBy(recorded.getStatements().get(id).getCaller()));
        final String first = tables.isEmpty() ? null : tables.get(0);
        if (WRITES.contains(read.getKind()) && first != null && first.equals(read.getTables().get(0))) {
            resolver.getSchema().table(first).setWritten();
        }
    }

    // The columns read by name from the results of statements on one table, or on several
    private void results(final boolean ofOneTable) {
        for (final String[] column : recorded.getColumns()) {
            final ReadStatement read = reads.get(column[0]);
            if (read != null && read.getTables().size() <= 1 == ofOneTable) {
                result(read, column[1], column[2]);
            }
        }
    }

    private void result(final ReadStatement read, final String column, final String getter) {
        final Reference named = read.resultColumn(column);
        final InferredColumn found = resolver.column(read, named == null ? new Reference(null, column) : named);
        if (found != null) {
            found.add(new Evidence(Evidence.SEEN, SqlTypes.ofGetter(getter), getter));
        }
    }
}
