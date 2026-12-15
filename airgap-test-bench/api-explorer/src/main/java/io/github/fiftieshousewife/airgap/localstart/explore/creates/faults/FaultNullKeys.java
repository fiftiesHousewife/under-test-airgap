package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.NullKeys;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The names, with their types, the application's code read a value by that a NullPointerException a try met was null
 * for, down its frames (see NullKeys#along), read from the class files on its class path; first the name its message
 * is, alone, as Objects.requireNonNull(locale, "locale") throws it, where the application's line holds that name. For
 * any other fault, the name of a read that threw, where the code reads it as a list or an object (see
 * NullKeys#readAs), as a body sending a list as text meets; not for an exception of the application's own code, which
 * a rule it checks throws.
 */
public final class FaultNullKeys implements Function<Fault, Map<String, String>> {

    private static final String NULL_POINTER = "java.lang.NullPointerException";
    private static final int CODE_PARTS = 3;
    private static final Pattern BARE_NAME = Pattern.compile("[a-z][A-Za-z0-9_]*");

    private final NullKeys keys;

    /** @param classPath the application's class path */
    public FaultNullKeys(final List<File> classPath) {
        this.keys = new NullKeys(new ClassFiles(new ClassPathFiles(classPath)));
    }

    @Override
    public Map<String, String> apply(final Fault fault) {
        if (!NULL_POINTER.equals(fault.getException())) {
            return readAs(fault);
        }
        final Map<String, String> named = new LinkedHashMap<>();
        bareName(fault).ifPresent(name -> named.put(name, "string"));
        if (fault.getAt() != null) {
            keys.along(fault.nearFrames().stream().map(ThrownAt::of).collect(Collectors.toList()), fault.getText())
                    .forEach(named::putIfAbsent);
        }
        return named;
    }

    // The message, if it is a name alone that the application's first frame holds as a constant, or whose class isn't
    // read; not a JDK method's parameter, as DateTimeFormatter's parse names a null text
    private Optional<String> bareName(final Fault fault) {
        final String text = fault.getText() == null ? "" : fault.getText().trim();
        return BARE_NAME.matcher(text).matches() && !isTheJdks(fault, text) ? Optional.of(text) : Optional.empty();
    }

    private boolean isTheJdks(final Fault fault, final String name) {
        final List<String> frames = fault.nearFrames();
        return !frames.isEmpty() && frames.get(0) != null && keys.lacksConstant(ThrownAt.of(frames.get(0)), name);
    }

    // The name of a read that threw, where the code reads it as a list or an object; none for an exception of the
    // application's own code, a rule it checks rather than a read that failed, as a read throws the JDK's exception or
    // its JSON library's
    private Map<String, String> readAs(final Fault fault) {
        final List<ThrownAt> frames = fault.getAt() == null ? Collections.<ThrownAt>emptyList()
                : fault.nearFrames().stream().map(ThrownAt::of).collect(Collectors.toList());
        return frames.stream().skip(1).anyMatch(frame -> sameCode(fault.getException(), frame.getClassName()))
                ? Collections.emptyMap() : keys.readAs(frames);
    }

    // Whether two classes' names share the first three parts of their packages, as one application's classes do
    private static boolean sameCode(final String one, final String other) {
        return one != null && codeOf(one).equals(codeOf(other));
    }

    private static List<String> codeOf(final String className) {
        final List<String> parts = Arrays.asList(className.split("\\."));
        return parts.subList(0, Math.min(CODE_PARTS, parts.size() - 1));
    }
}
