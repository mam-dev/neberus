package net.oneandone.neberus.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Describes an OAuth2 scope.
 */
@Target({})
@Retention(RetentionPolicy.SOURCE)
public @interface ApiOAuthScope {

    /**
     * @return scope name
     */
    String name();

    /**
     * @return description of the scope
     */
    String description() default "";
}
