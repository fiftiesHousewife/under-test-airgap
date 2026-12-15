package io.github.fiftieshousewife.airgap.agent.routes;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

/**
 * A Struts 1 DispatchAction with two methods, chosen by the request's method parameter. Each takes the four parameters
 * Struts 1 calls a dispatched method with.
 */
public class OrdersDispatch extends DispatchAction {

    /** @return where to go once the order is saved */
    public ActionForward save(final ActionMapping mapping, final ActionForm form, final HttpServletRequest request,
            final HttpServletResponse response) {
        return mapping.findForward("saved");
    }

    /** @return where to go to list the orders */
    public ActionForward list(final ActionMapping mapping, final ActionForm form, final HttpServletRequest request,
            final HttpServletResponse response) {
        return mapping.findForward("list");
    }
}
