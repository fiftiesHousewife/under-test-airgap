package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.CodeValues;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.localstart.servers.mail.MailServers;
import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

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
        final FaultCodeValues values = new FaultCodeValues(classPath);
        return new MailedValues(values, values::held, new File(record.getParentFile(), MailServers.LOG));
    }

    @Override
    public Map<String, List<String>> apply(final Fault fault, final Set<String> names) {
        return fault.getAt() == null ? Collections.emptyMap() : values.near(ThrownAt.of(fault.getAt()), callers(fault),
                names);
    }

    // The names the code the fault was thrown in compares with a value it holds
    Set<String> held(final Fault fault, final Set<String> names) {
        return fault == null || fault.getAt() == null ? Collections.emptySet()
                : values.comparedWithValues(ThrownAt.of(fault.getAt()), callers(fault), names);
    }

    // The frames outside the one the fault was thrown at, innermost first, past a framework's proxies and interceptors
    private static List<ThrownAt> callers(final Fault fault) {
        final List<String> frames = fault.getFrames() == null ? Collections.<String>emptyList() : fault.getFrames();
        return frames.stream().skip(1).map(ThrownAt::of).collect(Collectors.toList());
    }
}
