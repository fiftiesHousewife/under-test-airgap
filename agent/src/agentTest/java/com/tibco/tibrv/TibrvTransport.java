package com.tibco.tibrv;

/** Stands in for TIBCO Rendezvous's transport: sending does nothing, as no daemon is reached. */
public abstract class TibrvTransport {

    public void send(final TibrvMsg message) throws TibrvException {
        message.markSent();
    }
}
