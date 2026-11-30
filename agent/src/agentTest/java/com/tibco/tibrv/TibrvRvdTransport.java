package com.tibco.tibrv;

/** Stands in for TIBCO Rendezvous's transport to a daemon, with the real one's constructors and getters. */
public class TibrvRvdTransport extends TibrvTransport {

    private final String service;
    private final String network;
    private final String daemon;

    /** @throws TibrvException if refused */
    public TibrvRvdTransport() throws TibrvException {
        this(null, null, null);
    }

    /**
     * @param service the service, or null for the default
     * @param network the network, or null for the default
     * @param daemon the daemon, or null for the default
     * @throws TibrvException if refused
     */
    public TibrvRvdTransport(final String service, final String network, final String daemon) throws TibrvException {
        this.service = service == null ? "" : service;
        this.network = network;
        this.daemon = daemon;
    }

    /** @return the service */
    public String getService() {
        return service;
    }

    /** @return the network */
    public String getNetwork() {
        return network;
    }

    /** @return the daemon */
    public String getDaemon() {
        return daemon;
    }
}
