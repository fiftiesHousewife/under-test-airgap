package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.function.Supplier;
import java.util.stream.Stream;

// The stand-in database's rows, read through the application's own mapping: a repository's entity, the entity's
// table, and each field's column, embedded object or link to another row
public final class DbRows {

    private static final int DEEPEST = 30;
    private static final Sql ID = Sql.plain("ID");
    final Map<String, List<Object>> idsByTable = new HashMap<>();
    final Entities entities;
    @SuppressFBWarnings(value = "UWF_FIELD_NOT_INITIALIZED_IN_CONSTRUCTOR",
            justification = "Set by open, before the solve reads any row")
    Connection db;
    private final Supplier<Walker> classes;
    private String openUrl;

    /** @param classes the walker of the application's classes, once they have been read */
    public DbRows(final Supplier<Walker> classes) {
        this.classes = classes;
        this.entities = new Entities(classes);
    }

    Walker walker() {
        return classes.get();
    }

    /** @throws SQLException if the stand-in database at the address can't be reached; else its connection is kept */
    @SuppressFBWarnings(value = "HARD_CODE_PASSWORD",
            justification = "H2's own user, with no password, on the stand-in database the test bench started")
    public void open(final String url) throws SQLException {
        if (url == null || isOpenOn(url)) {
            return;
        }
        close();
        openUrl = url;
        try {
            final Driver h2 = (Driver) Class.forName("org.h2.Driver", true, DbRows.class.getClassLoader())
                    .getConstructor()
                    .newInstance();
            final Properties login = new Properties();
            login.setProperty("user", "sa");
            login.setProperty("password", "");
            db = h2.connect(url, login);
        } catch (ReflectiveOperationException e) {
            throw new SQLException(e);
        }
    }

    /** @param connection a connection to the stand-in database, the rows are read through, closed with them */
    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The connection is shared on purpose, to be read")
    public void use(final Connection connection) {
        db = connection;
    }

    private boolean isOpenOn(final String url) throws SQLException {
        return url.equals(openUrl) && db != null && !db.isClosed();
    }

    /** Forgets the ids read, as the rows may have changed since. */
    public void forgetIds() {
        idsByTable.clear();
    }

    /** @throws SQLException if the connection can't be closed */
    public void close() throws SQLException {
        if (db != null) {
            db.close();
        }
        db = null;
    }

    /**
     * @param e a term holding a repository's lookup
     * @param depth how deep in the term this is, to stop on terms that refer to themselves
     * @return the ids the lookup's table holds, which a body's id field may take
     */
    public List<Object> idsIn(final Term e, final int depth) {
        final List<Object> out = new ArrayList<>();
        if (e == null || depth > DEEPEST || db == null) {
            return out;
        }
        out.addAll(repositoryIds(e));
        Terms.parts(e).forEach(x -> out.addAll(idsIn(x, depth + 1)));
        return out;
    }

    private List<Object> repositoryIds(final Term e) {
        if (!(e instanceof CallTo) || !((CallTo) e).isOnRepository()) {
            return Collections.emptyList();
        }
        final String entity = entities.entityOf(((CallTo) e).getOwner());
        final String t = entity == null ? null : entities.table(entity);
        return t == null ? Collections.emptyList() : idsByTable.computeIfAbsent(t, this::ids);
    }

    // The first few ids of a table, read again only once the ids are forgotten
    @SuppressFBWarnings(value = {"SQL_INJECTION_JDBC", "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE"},
            justification = "The table's name comes from the application's own entity classes, never from a request")
    List<Object> ids(final String table) {
        final List<Object> out = new ArrayList<>();
        try (Statement s = db.createStatement();
                ResultSet r = s.executeQuery(Sql.of("SELECT {} FROM {} ORDER BY {} LIMIT 3", ID,
                        Sql.plain(table.toUpperCase(Locale.ROOT)), ID).toString())) {
            while (r.next()) {
                out.add(r.getLong(1));
            }
        } catch (SQLException | IllegalArgumentException e) {
            return out;
        }
        return out;
    }

    // Whether a condition reads a row: it calls a method of a repository or of a class that holds one
    boolean isOnRows(final Condition c) {
        return Stream.of(c.getLeft(), c.getRight())
                .flatMap(Terms::within)
                .anyMatch(t -> t instanceof CallTo && entities.entityOf(((CallTo) t).getOwner()) != null);
    }

    /** @return whether a call finds rows: a repository's method, or a wrapper's, held in a field or a bean's */
    public boolean isFind(final CallTo call) {
        final Term r = call.getReceiver();
        return (r instanceof FieldRead || r instanceof Merge && ((Merge) r).isEach(v -> v instanceof FieldRead))
                && entities.entityOf(call.getOwner()) != null;
    }
}
