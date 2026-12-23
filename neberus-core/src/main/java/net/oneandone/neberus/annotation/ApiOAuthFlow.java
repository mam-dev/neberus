package net.oneandone.neberus.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Defines one OpenAPI OAuth2 flow. Authorization-code and implicit flows require an authorization URL;
 * password, client-credentials, and authorization-code flows require a token URL.
 */
@Target({})
@Retention(RetentionPolicy.SOURCE)
public @interface ApiOAuthFlow {

    /**
     * @return the OAuth2 flow type
     */
    Type type();

    /**
     * @return authorization URL for implicit and authorization-code flows
     */
    String authorizationUrl() default "";

    /**
     * @return token URL for password, client-credentials, and authorization-code flows
     */
    String tokenUrl() default "";

    /**
     * @return optional refresh URL
     */
    String refreshUrl() default "";

    /**
     * @return scopes available to this flow
     */
    ApiOAuthScope[] scopes() default {};

    enum Type {
        IMPLICIT, PASSWORD, CLIENT_CREDENTIALS, AUTHORIZATION_CODE
    }
}
