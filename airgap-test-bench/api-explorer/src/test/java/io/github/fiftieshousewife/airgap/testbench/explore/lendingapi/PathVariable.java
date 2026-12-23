package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// The lending API's binding of a path's variable to a handler's parameter, by the variable's name, as Spring's
// annotation of this name binds one; the explorer's tests don't depend on Spring
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface PathVariable {
    String value();
}
