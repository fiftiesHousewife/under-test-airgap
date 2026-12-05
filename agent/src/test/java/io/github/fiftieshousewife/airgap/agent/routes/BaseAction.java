package io.github.fiftieshousewife.airgap.agent.routes;

import com.opensymphony.xwork2.ActionSupport;
import com.opensymphony.xwork2.ModelDriven;

/**
 * A base for Struts 2 actions whose request fields go to a model, named by each action's type argument.
 *
 * @param <T> the model's class
 */
public class BaseAction<T> extends ActionSupport implements ModelDriven<T> {

    private static final long serialVersionUID = 1L;
    private int page;

    /** @param page which page of a list to show */
    public void setPage(final int page) {
        this.page = page;
    }

    @Override
    public T getModel() {
        return null;
    }

    /** @return the page asked for */
    public int getPage() {
        return page;
    }
}
