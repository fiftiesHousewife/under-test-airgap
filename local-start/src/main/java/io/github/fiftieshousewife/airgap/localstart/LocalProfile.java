package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.databases.DialectStandIns;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.Profiles;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.util.List;
import java.util.stream.Collectors;

// The loop gives a Spring application its stand-ins as settings in application-local.properties, which Spring reads
// only with the local profile active: a start whose arguments, environment or own settings choose other profiles
// would reach the real systems' addresses. So before the first start, a Spring application with a stand-in given as a
// setting must have the local profile among those active. H2 in a database's dialect needs none: the agent redirects
// its connections.
final class LocalProfile {

    private LocalProfile() {
    }

    // Throws, saying what to add, if the start would never read the loop's settings
    static void checkActive(final List<ExternalSystem> systems, final Profiles profiles, final List<Resource> files) {
        final List<String> bySetting = systems.stream()
                .filter(system -> !DialectStandIns.APPROACH.equals(system.getApproach())).map(ExternalSystem::getId)
                .collect(Collectors.toList());
        if (!bySetting.isEmpty() && files.stream().anyMatch(Profiles::isSettings) && !profiles.isActive("local")) {
            throw new IllegalArgumentException("airgap: the stand-ins for " + String.join(", ", bySetting)
                    + " are settings in the local profile, which this start doesn't make active: add local to the"
                    + " profiles in the arguments, such as --spring.profiles.active=<yours>,local");
        }
    }
}
