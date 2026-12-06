package ma.emsi.ambugo.user.keycloak;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Propriétés "ambugo.keycloak.*" définies dans config-repo/user-service.properties. */
@ConfigurationProperties(prefix = "ambugo.keycloak")
public record KeycloakProperties(
        String serverUrl,
        String realm,
        String clientId,
        String clientSecret
) {}
