package io.github.fiftieshousewife.airgap.agent.comparisons;

/**
 * The calls in the application's own code that led to where each thread is, so each comparison is kept with the call
 * that led to the method making it. Each rewritten method takes a place on its thread's chain as it starts, with its
 * number in the table of places, and gives it up as it returns or throws; each call it makes first marks itself, by
 * which call of the method it is, as the call its place is on. The call that led to a method is the one marked on the
 * place below its own. Loaded by the bootstrap class loader, like the gate.
 */
public final class CallChain {

    public static final int NO_CALL = -1;
    private static final ThreadLocal<ChainPlaces> CHAIN = ThreadLocal.withInitial(ChainPlaces::new);

    private CallChain() {
    }

    /** @param method the method's number, given as its class was rewritten, as the method starts */
    public static void entered(final int method) {
        CHAIN.get().entered(method);
    }

    /** @param call which call of its method it is, counted from 0, before the method makes it */
    public static void calling(final int call) {
        CHAIN.get().calling(call);
    }

    /** As a rewritten method returns or throws. */
    public static void left() {
        CHAIN.get().left();
    }

    // As a request ends on this thread, outside every method of the application's: a method that left no place, as a
    // constructor that threw before its first constructor returned, leaves no place behind for the next request
    static void emptied() {
        CHAIN.get().emptied();
    }

    // The method and the call in it that led to the method this thread is in, as "method,call"; NO_CALL for both where
    // none of the application's code made it
    static String leadingCall() {
        return CHAIN.get().leadingCall();
    }
}
