package io.github.fiftieshousewife.airgap.agent.comparisons;

// Each probe of Comparisons a rewritten method calls, with the values it copies from the stack
enum Probe {
    OBJECTS("objects", "(Ljava/lang/Object;Ljava/lang/Object;I)V"),
    INTS("ints", "(III)V"),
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
}
