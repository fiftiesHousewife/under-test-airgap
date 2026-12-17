package io.github.fiftieshousewife.airgap.agent.comparisons;

// Each probe of Comparisons a rewritten method calls, with the values it copies from the stack
enum Probe {
    OBJECTS("objects", "(Ljava/lang/Object;Ljava/lang/Object;I)V"),
    RETURNED("returned", "(II)V"),
    ORDERED("ordered", "(II)V"),
    FOUND("found", "(Ljava/lang/Object;I)V"),
    INTS("ints", "(III)V"),
    ZERO("zero", "(II)V"),
    NULLS("nulls", "(Ljava/lang/Object;I)V"),
    BRANCH("branch", "(II)V"),
    INDEX("index", "(Ljava/lang/Object;II)V");

    private final String method;
    private final String descriptor;

    Probe(final String method, final String descriptor) {
        this.method = method;
        this.descriptor = descriptor;
    }

    String getMethod() {
        return method;
    }

    String getDescriptor() {
        return descriptor;
    }

    // The probe after a comparing call, by what the call returns: a boolean, an ordering's int, or an object, as
    // Enum.valueOf returns
    static Probe after(final String descriptor) {
        if (descriptor.endsWith(")Z")) {
            return RETURNED;
        }
        return descriptor.endsWith(")I") ? ORDERED : FOUND;
    }
}
