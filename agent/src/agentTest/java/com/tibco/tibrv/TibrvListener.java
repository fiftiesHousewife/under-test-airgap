package com.tibco.tibrv;

/**
 * Stands in for TIBCO Rendezvous's listener. The real one also takes an event queue and a closure; the agent finds the
 * transport and the subject among whatever arguments there are.
 */
public class TibrvListener {

    private final String subject;

    /**
     * @param callback what's called with each message
     * @param transport the transport listened on
     * @param subject the subject listened to
     * @throws TibrvException never here
     */
    public TibrvListener(final Object callback, final TibrvTransport transport, final String subject)
            throws TibrvException {
        this.subject = subject;
    }

    /** @return the subject listened to */
    public String getSubject() {
        return subject;
    }
}
