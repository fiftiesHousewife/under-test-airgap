package io.github.fiftieshousewife.airgap.localstart.servers;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a deliberate use of a JDK API the forbidden-API check refuses, so the check passes it. The reason is required,
 * and AGENTS.md lists each use.
 */
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR, ElementType.FIELD})
public @interface SuppressForbidden {

    /** @return why the use is needed, and why it is safe */
    String value();
}
