package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

/**
 * The request a solve is for: the handler's object, the class loader of the application it is in, the request's
 * arguments by the slot each takes in the handler's frame, the API document, the endpoint, and the handler's method.
 */
@Value
@Builder(toBuilder = true)
public class HandlerCall {

    ClassLoader app;
    Object self;
    Map<Integer, Object> realArgs;
    String document;
    String endpoint;
    String owner;
    String method;
    String descriptor;

    /** @return the handler's method */
    public MethodRef handler() {
        return new MethodRef(owner, method, descriptor);
    }
}
