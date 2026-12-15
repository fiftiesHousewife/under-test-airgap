package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.NullKeys;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import java.io.File;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The names, with their types, the application's code read a value by that a NullPointerException a try met was null
 * for, down its frames (see NullKeys#along), read from the class files on its class path; first the name its message
 * is, alone, as Objects.requireNonNull(locale, "locale") throws it, as text. For any other fault, the name of a read
 * that threw, where the code reads it as a list or an object (see NullKeys#readAs), as a body sending a list as text
 * meets.
 */
public final class FaultNullKeys implements Function<Fault, Map<String, String>> {

    private static final String NULL_POINTER = "java.lang.NullPointerException";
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
        if (fault.getText() != null && BARE_NAME.matcher(fault.getText().trim()).matches()) {
            named.put(fault.getText().trim(), "string");
        }
        if (fault.getAt() != null) {
            keys.along(fault.nearFrames().stream().map(ThrownAt::of).collect(Collectors.toList()), fault.getText())
                    .forEach(named::putIfAbsent);
        }
        return named;
    }

    // The name of a read that threw, where the code reads it as a list or an object
    private Map<String, String> readAs(final Fault fault) {
        return fault.getAt() == null ? Collections.emptyMap() : keys.readAs(fault.nearFrames().stream()
                .map(ThrownAt::of).collect(Collectors.toList()));
    }
}
