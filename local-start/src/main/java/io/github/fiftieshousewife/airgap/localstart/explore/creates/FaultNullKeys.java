package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.NullKeys;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// The names, with their types, the application's code read a value by that a NullPointerException a try met was null
// for, down its frames (see NullKeys#along), read from the class files on its class path; none for any other fault
final class FaultNullKeys implements Function<Fault, Map<String, String>> {

    private static final String NULL_POINTER = "java.lang.NullPointerException";

    private final NullKeys keys;

    FaultNullKeys(final List<File> classPath) {
        this.keys = new NullKeys(new ClassFiles(new ClassPathFiles(classPath)));
    }

    @Override
    public Map<String, String> apply(final Fault fault) {
        return NULL_POINTER.equals(fault.getException()) && fault.getAt() != null
                ? keys.along(fault.getFrames().stream().map(ThrownAt::of).collect(Collectors.toList()))
                : Collections.emptyMap();
    }
}
