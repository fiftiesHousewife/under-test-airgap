package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import io.github.fiftieshousewife.airgap.localstart.classpath.ProgramCommand;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.GuardReader;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.PassingValuesProgram;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.SeparateJvmPassingValues;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.NullEmbedded;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.ConditionRows;
import java.io.File;
import java.util.List;
import java.util.function.Predicate;

/**
 * The rows put in a state with SQL, where the API has no request for it: a row put in the state a check in the
 * application's code needs, when the application's start is given, its class files read from its class path and the
 * values put to the check in a JVM started as it is (see GuardStates); and a row whose embedded object the code found
 * null, read from the same class files (see EmbeddedStates).
 */
public final class CodeStates {

    private CodeStates() {
    }

    /**
     * @param start the application's start command
     * @param record the SQL record, beside which the check's values are written
     * @param rows the stand-in's rows
     * @return whether either put a row in a state
     */
    public static Predicate<TryOutcome> of(final List<String> start, final File record, final ConditionRows rows) {
        final File folder = record.getAbsoluteFile().getParentFile();
        final List<String> program = ProgramCommand.of(start, new File(folder, "passing-values-calls.jsonl"),
                PassingValuesProgram.class.getName());
        final ClassPathFiles classes = new ClassPathFiles(ProgramCommand.classPath(start));
        final Predicate<TryOutcome> guards = program.isEmpty() ? ignored -> false : GuardStates.builder()
                .reader(new GuardReader(classes)).values(new SeparateJvmPassingValues(program, folder)).rows(rows)
                .build();
        return guards.or(new EmbeddedStates(new NullEmbedded(new ClassFiles(classes)), rows));
    }
}
