package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import lombok.Value;

// One choice's start and end: the example it started from, the body it chose, and what judged it
@Value
class Choosing {

    Object example;
    Object body;
    Judge judge;
}
