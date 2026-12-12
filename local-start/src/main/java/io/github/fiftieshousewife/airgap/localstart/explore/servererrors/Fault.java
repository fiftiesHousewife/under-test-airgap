package io.github.fiftieshousewife.airgap.localstart.explore.servererrors;

import lombok.Value;

/**
 * The first exception a request met, as the agent kept it: the messages of it and its causes, its class, and the
 * frame it was thrown at, a.b.C.method:12.
 */
@Value
public class Fault {

    String text;
    String exception;
    String at;
}
