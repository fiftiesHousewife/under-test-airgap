package io.github.fiftieshousewife.airgap.localstart.databases;

import java.io.File;
import lombok.Builder;
import lombok.Value;

/** How the loop starts its database servers: with which java, on which fetched jars, logging into which folder. */
@Value
@Builder
public class ServerLaunch {
    String java;
    ServerLibraries libraries;
    File folder;
}
