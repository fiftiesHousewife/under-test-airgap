package io.github.fiftieshousewife.airgap.agent.routes;

import com.opensymphony.xwork2.ActionSupport;

/** A Struts 2 action with two action methods and two fields, named in struts.xml by a Spring bean's id. */
public class OrderAction extends ActionSupport {

    private static final long serialVersionUID = 1L;
    private String id;
    private String customer;

    /** @return the result's name */
    public String list() {
        return customer;
    }

    /** @return the result's name */
    public String cancel() {
        return id;
    }

    /** @return the order's id */
    public String getId() {
        return id;
    }

    /** @param id the order's id */
    public void setId(final String id) {
        this.id = id;
    }

    /** @param customer whose orders to list */
    public void setCustomer(final String customer) {
        this.customer = customer;
    }

    @Override
    public String toString() {
        return id;
    }
}
