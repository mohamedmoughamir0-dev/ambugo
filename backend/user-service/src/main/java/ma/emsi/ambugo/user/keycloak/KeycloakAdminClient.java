package ma.emsi.ambugo.user.keycloak;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * Appelle l'API REST d'administration de Keycloak avec le compte de service
 * du client "ambugo-user-service" (flux OAuth2 client_credentials).
 */
@Component
public class KeycloakAdminClient {

    private final KeycloakProperties props;
    private final RestClient http;

    public KeycloakAdminClient(KeycloakProperties props, RestClient.Builder builder) {
        this.props = props;
        this.http = builder.baseUrl(props.serverUrl()).build();
    }

    /** Crée l'utilisateur dans Keycloak et renvoie son identifiant. */
    public String creerUtilisateur(String email, String prenom, String nom, String motDePasse, boolean actif) {
        Map<String, Object> utilisateur = Map.of(
                "username", email,
                "email", email,
                "firstName", prenom,
                "lastName", nom,
                "enabled", actif,
                "emailVerified", true,
                "credentials", List.of(Map.of("type", "password", "value", motDePasse, "temporary", false))
        );
        try {
            ResponseEntity<Void> reponse = http.post()
                    .uri("/admin/realms/{realm}/users", props.realm())
                    .headers(h -> h.setBearerAuth(token()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(utilisateur)
                    .retrieve()
                    .toBodilessEntity();
            URI location = reponse.getHeaders().getLocation();
            if (location == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Réponse Keycloak inattendue");
            }
            String chemin = location.getPath();
            return chemin.substring(chemin.lastIndexOf('/') + 1);
        } catch (HttpClientErrorException.Conflict e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé");
        } catch (RestClientException e) {
            throw indisponible(e);
        }
    }

    /** Donne un rôle du realm (CLIENT, AMBULANCIER, ...) à l'utilisateur. */
    public void attribuerRole(String keycloakId, String role) {
        try {
            JsonNode representation = http.get()
                    .uri("/admin/realms/{realm}/roles/{role}", props.realm(), role)
                    .headers(h -> h.setBearerAuth(token()))
                    .retrieve()
                    .body(JsonNode.class);
            http.post()
                    .uri("/admin/realms/{realm}/users/{id}/role-mappings/realm", props.realm(), keycloakId)
                    .headers(h -> h.setBearerAuth(token()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(List.of(representation))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw indisponible(e);
        }
    }

    /** Active ou désactive le compte (un compte désactivé ne peut pas se connecter). */
    public void changerActivation(String keycloakId, boolean actif) {
        try {
            http.put()
                    .uri("/admin/realms/{realm}/users/{id}", props.realm(), keycloakId)
                    .headers(h -> h.setBearerAuth(token()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("enabled", actif))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw indisponible(e);
        }
    }

    /** Utilisé pour annuler une inscription si l'enregistrement en base échoue. */
    public void supprimerUtilisateur(String keycloakId) {
        try {
            http.delete()
                    .uri("/admin/realms/{realm}/users/{id}", props.realm(), keycloakId)
                    .headers(h -> h.setBearerAuth(token()))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException ignored) {
            // on ne masque pas l'erreur d'origine
        }
    }

    private String token() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", props.clientId());
        form.add("client_secret", props.clientSecret());

        JsonNode reponse = http.post()
                .uri("/realms/{realm}/protocol/openid-connect/token", props.realm())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(JsonNode.class);
        if (reponse == null || !reponse.hasNonNull("access_token")) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Impossible d'obtenir un token Keycloak");
        }
        return reponse.get("access_token").asText();
    }

    private ResponseStatusException indisponible(RestClientException e) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "Service d'authentification indisponible, réessayez plus tard", e);
    }
}
