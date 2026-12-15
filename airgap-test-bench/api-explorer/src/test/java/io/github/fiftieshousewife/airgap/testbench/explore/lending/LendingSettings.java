package io.github.fiftieshousewife.airgap.testbench.explore.lending;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.validators.fixture.Checks;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// The small lending API's explore settings, and the command that starts it, whose class path is the test's classes,
// so the code at a failure's frame is read as an application's
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The jar H2 is loaded from")
final class LendingSettings {

    private LendingSettings() {
    }

    static String of(final int port, final List<String> targets) {
        final Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("base", String.format(Locale.ROOT, "http://127.0.0.1:%d", port));
        settings.put("start", Collections.singletonList("/v3/api-docs"));
        settings.put("patience_per_route", 3);
        settings.put("requests_per_route", 10);
        settings.put("routes", targets);
        return JsonWriting.of(settings);
    }

    static List<String> start() throws IOException {
        try {
            return Arrays.asList("java", "-cp", folderOf(SmallLending.class) + File.pathSeparator
                    + folderOf(Checks.class), SmallLending.class.getName());
        } catch (URISyntaxException unread) {
            throw new IOException(unread);
        }
    }

    // The folder or jar a class was compiled into: the lending API's own, and its validators' checks, which the
    // constraints module's tests hold
    private static String folderOf(final Class<?> type) throws URISyntaxException {
        return new File(type.getProtectionDomain().getCodeSource().getLocation().toURI()).getPath();
    }
}
