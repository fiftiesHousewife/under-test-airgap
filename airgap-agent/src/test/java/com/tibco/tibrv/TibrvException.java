package com.tibco.tibrv;

/** Stands in for TIBCO Rendezvous's exception, with the constructor the agent looks for. */
public class TibrvException extends Exception {
    private static final long serialVersionUID = 1L;
    private final int status;

    /**
     * @param message what went wrong
     * @param status Rendezvous's status code
     */
    public TibrvException(final String message, final int status) {
        super(message);
        this.status = status;
    }

    /** @return Rendezvous's status code */
    public int getStatus() {
        return status;
    }
}
