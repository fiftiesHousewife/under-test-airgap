package com.tibco.tibrv;

/** Stands in for TIBCO Rendezvous's message: a subject, and whether it was sent. */
public class TibrvMsg {

    private String subject;
    private boolean sent;

    /** @param subject the subject to send to */
    public void setSendSubject(final String subject) {
        this.subject = subject;
    }

    /** @return the subject to send to */
    public String getSendSubject() {
        return subject;
    }

    void markSent() {
        sent = true;
    }

    /** @return whether the message was sent */
    public boolean wasSent() {
        return sent;
    }
}
