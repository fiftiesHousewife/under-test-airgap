package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.passing;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// Binds a parameter to a request's value of the name, as JAX-RS's annotation of the same name does
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface QueryParam {

    String value();
}
