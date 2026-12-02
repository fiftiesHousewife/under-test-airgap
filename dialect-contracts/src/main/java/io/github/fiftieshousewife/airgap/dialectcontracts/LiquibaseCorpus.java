package io.github.fiftieshousewife.airgap.dialectcontracts;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.sql.Connection;
import java.util.List;
import liquibase.Scope;
import liquibase.command.CommandScope;
import liquibase.command.core.UpdateCommandStep;
import liquibase.command.core.helpers.ChangeExecListenerCommandStep;
import liquibase.command.core.helpers.DbUrlConnectionArgumentsCommandStep;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.DirectoryResourceAccessor;
import lombok.Builder;
import lombok.Getter;
import lombok.Singular;

/**
 * A Liquibase changelog kept in a folder, run as its application runs it: once for each set of contexts, in order.
 * Each changeset is a change, named as Liquibase records it ({@code <file>::<id>::<author>}), and how it ran is what
 * Liquibase recorded: {@code EXECUTED}, or {@code MARK_RAN} where a precondition said not to.
 */
@Getter
@Builder
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "Liquibase's command API throws Exception")
public final class LiquibaseCorpus implements Corpus {

    private final String name;
    private final File folder;
    private final String changelog;
    private final File rules;
    @Singular
    private final List<String> runs;

    @Override
    public List<String> replay(final Connection connection, final Ledger ledger) throws Exception {
        final Database database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(new JdbcConnection(connection));
        final DirectoryResourceAccessor accessor = new DirectoryResourceAccessor(folder);
        try {
            for (final String contexts : runs) {
                Scope.child(Scope.Attr.resourceAccessor.name(), accessor, () -> update(database, contexts, ledger));
            }
        } finally {
            accessor.close();
        }
        return Changes.recorded(connection);
    }

    private void update(final Database database, final String contexts, final Ledger ledger) throws Exception {
        new CommandScope(UpdateCommandStep.COMMAND_NAME)
                .addArgumentValue(DbUrlConnectionArgumentsCommandStep.DATABASE_ARG, database)
                .addArgumentValue(UpdateCommandStep.CHANGELOG_FILE_ARG, changelog)
                .addArgumentValue(UpdateCommandStep.CONTEXTS_ARG, contexts)
                .addArgumentValue(ChangeExecListenerCommandStep.CHANGE_EXEC_LISTENER_ARG, ChangeStarts.telling(ledger))
                .execute();
    }
}
