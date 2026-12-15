package io.github.fiftieshousewife.airgap.agent.routes;

/** A model-driven Struts 2 action, whose model is an OrderForm. */
public class StaffAction extends BaseAction<OrderForm> {

    private static final long serialVersionUID = 1L;

    /** @return the result's name */
    public String save() {
        return SUCCESS;
    }
}
