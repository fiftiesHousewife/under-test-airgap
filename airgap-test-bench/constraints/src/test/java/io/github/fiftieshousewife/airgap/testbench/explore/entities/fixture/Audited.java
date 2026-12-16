package io.github.fiftieshousewife.airgap.testbench.explore.entities.fixture;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

// A superclass JPA doesn't map, whose field no table of a class extending it keeps
@SuppressFBWarnings(value = "UUF_UNUSED_FIELD", justification = "Read only as a class file")
public class Audited {

    private String createdBy;
}
