package io.github.fiftieshousewife.airgap.localstart.databases;

import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import java.io.File;
import lombok.Builder;
import lombok.Value;

/**
 * How the loop starts its database servers: with which java, on which fetched jars, logging into which folder, and
 * where each system's schema is, which each server makes before every start.
 */
@Value
@Builder
public class ServerLaunch {
    String java;
    ServerLibraries libraries;
    File folder;
    SchemaFiles schemas;
}
