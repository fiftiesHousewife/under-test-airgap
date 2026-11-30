package io.github.fiftieshousewife.airgap.gradle.localstart;

import lombok.Value;

/** A setting the loop writes into the local profile, with why: the system it stands in for. */
@Value
public class StandIn {
    String value;
    String why;
}
