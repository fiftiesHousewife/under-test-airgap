package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.CodeValues;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.localstart.servers.MailServers;
import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * The values the application's code takes for each of a create's fields, by the last part of its name, read from the
 * class files nearest the frame of the exception a try met (see CodeValues); none for a fault with no frame.
 */
public final class FaultCodeValues implements BiFunction<Fault, Set<String>, Map<String, List<String>>> {

    private final CodeValues values;

    /** @param classPath the application's class path */
    public FaultCodeValues(final List<File> classPath) {
        this.values = new CodeValues(new ClassPathFiles(classPath));
    }

    /**
     * @param classPath the application's class path
     * @param record the agent's record of the SQL, beside which the mail stand-in's log is kept
     * @return the values the code takes, with first those links in the mail the application sent give each name
     */
    public static BiFunction<Fault, Set<String>, Map<String, List<String>>> of(final List<File> classPath,
            final File record) {
        return new MailedValues(new FaultCodeValues(classPath), new File(record.getParentFile(), MailServers.LOG));
    }

    @Override
    public Map<String, List<String>> apply(final Fault fault, final Set<String> names) {
        return fault.getAt() == null ? Collections.emptyMap() : values.near(ThrownAt.of(fault.getAt()), names);
    }
}
