package io.github.fiftieshousewife.airgap.agent.routes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.apache.struts.action.ActionForm;

/** A Struts 1 form bean with one field. */
@SuppressFBWarnings(value = "STRUTS_FORM_VALIDATION", justification = "A test action no request ever reaches")
public class ShippingForm extends ActionForm {

    private static final long serialVersionUID = 1L;
    private String address;

    /** @return where the order goes */
    public String getAddress() {
        return address;
    }

    /** @param address where the order goes */
    public void setAddress(final String address) {
        this.address = address;
    }
}
