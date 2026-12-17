package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import lombok.Value;

/**
 * A branch an instruction depends on, and the side that leads to it: the index of the instruction the branch goes to
 * on that side.
 */
@Value
public class Dependence {

    int branch;
    int side;
}
