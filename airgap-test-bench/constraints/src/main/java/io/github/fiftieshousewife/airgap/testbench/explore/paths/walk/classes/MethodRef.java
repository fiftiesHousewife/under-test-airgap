package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import lombok.Value;

/** A method, by its class's internal name, its name and its descriptor. */
@Value
public class MethodRef {
    String owner;
    String name;
    String desc;
}
