package io.github.fiftieshousewife.airgap.agent.routes;

import com.opensymphony.xwork2.ObjectFactory;

/** An object factory that resolves the bean id orderAction to its class, as Struts' Spring plugin's does. */
public class StrutsBeans extends ObjectFactory {

    private static final long serialVersionUID = 1L;

    @Override
    public Class<?> getClassInstance(final String className) throws ClassNotFoundException {
        return "orderAction".equals(className) ? OrderAction.class : super.getClassInstance(className);
    }
}
