package ma.emsi.ambugo.user.service;

import ma.emsi.ambugo.user.dto.InscriptionRequest;
import ma.emsi.ambugo.user.dto.UtilisateurDto;
import ma.emsi.ambugo.user.keycloak.KeycloakAdminClient;
import ma.emsi.ambugo.user.model.Role;
import ma.emsi.ambugo.user.model.StatutCompte;
import ma.emsi.ambugo.user.model.Utilisateur;
import ma.emsi.ambugo.user.repository.UtilisateurRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UtilisateurServiceTest {

    private static final String KEYCLOAK_ID = "kc-123";

    @Mock
    private UtilisateurRepository repo;

    @Mock
    private KeycloakAdminClient keycloak;

    @InjectMocks
    private UtilisateurService service;

    private static InscriptionRequest demande(Role role, String matricule) {
        return new InscriptionRequest("Alaoui", "Sara", "  Sara.Alaoui@Test.ma ", "0600000000",
                "MotDePasse1!", role, matricule);
    }

    /** Le repository renvoie l'entité qu'on lui donne, comme le ferait la base. */
    private void baseOk() {
        when(repo.existsByEmail(anyString())).thenReturn(false);
        when(repo.saveAndFlush(any(Utilisateur.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("Le rôle ADMIN est refusé et rien n'est créé dans Keycloak")
    void roleAdminRefuse() {
        assertThatThrownBy(() -> service.inscrire(demande(Role.ADMIN, null)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST))
                .hasMessageContaining("administrateur");

        verifyNoInteractions(keycloak);
        verify(repo, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Le matricule est obligatoire pour un ambulancier")
    void matriculeObligatoirePourAmbulancier() {
        for (String matricule : new String[]{null, "", "   "}) {
            assertThatThrownBy(() -> service.inscrire(demande(Role.AMBULANCIER, matricule)))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST))
                    .hasMessageContaining("matricule");
        }
        verifyNoInteractions(keycloak);
    }

    @Test
    @DisplayName("Un email déjà utilisé renvoie 409 sans appeler Keycloak")
    void emailDejaUtilise() {
        when(repo.existsByEmail("sara.alaoui@test.ma")).thenReturn(true);

        assertThatThrownBy(() -> service.inscrire(demande(Role.CLIENT, null)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode()).isEqualTo(HttpStatus.CONFLICT))
                .hasMessageContaining("déjà utilisé");

        verifyNoInteractions(keycloak);
    }

    @Test
    @DisplayName("Un client est créé actif dans Keycloak et avec le statut ACTIF")
    void clientActif() {
        baseOk();
        when(keycloak.creerUtilisateur(anyString(), anyString(), anyString(), anyString(), anyBoolean()))
                .thenReturn(KEYCLOAK_ID);

        UtilisateurDto dto = service.inscrire(demande(Role.CLIENT, "IGNORE"));

        assertThat(dto.statut()).isEqualTo(StatutCompte.ACTIF);
        assertThat(dto.role()).isEqualTo(Role.CLIENT);
        assertThat(dto.email()).isEqualTo("sara.alaoui@test.ma");
        assertThat(dto.matricule()).isNull();
        verify(keycloak).creerUtilisateur("sara.alaoui@test.ma", "Sara", "Alaoui", "MotDePasse1!", true);
        verify(keycloak).attribuerRole(KEYCLOAK_ID, "CLIENT");
        verify(keycloak, never()).supprimerUtilisateur(anyString());
    }

    @Test
    @DisplayName("Un ambulancier est créé désactivé dans Keycloak et avec le statut EN_ATTENTE")
    void ambulancierEnAttente() {
        baseOk();
        when(keycloak.creerUtilisateur(anyString(), anyString(), anyString(), anyString(), anyBoolean()))
                .thenReturn(KEYCLOAK_ID);

        UtilisateurDto dto = service.inscrire(demande(Role.AMBULANCIER, " AMB-001 "));

        assertThat(dto.statut()).isEqualTo(StatutCompte.EN_ATTENTE);
        assertThat(dto.matricule()).isEqualTo("AMB-001");
        verify(keycloak).creerUtilisateur("sara.alaoui@test.ma", "Sara", "Alaoui", "MotDePasse1!", false);
        verify(keycloak).attribuerRole(KEYCLOAK_ID, "AMBULANCIER");

        ArgumentCaptor<Utilisateur> enregistre = ArgumentCaptor.forClass(Utilisateur.class);
        verify(repo).saveAndFlush(enregistre.capture());
        assertThat(enregistre.getValue().getKeycloakId()).isEqualTo(KEYCLOAK_ID);
    }

    @Test
    @DisplayName("Si l'enregistrement en base échoue, le compte Keycloak est supprimé (compensation)")
    void compensationSiEchecBase() {
        when(repo.existsByEmail(anyString())).thenReturn(false);
        when(keycloak.creerUtilisateur(anyString(), anyString(), anyString(), anyString(), anyBoolean()))
                .thenReturn(KEYCLOAK_ID);
        DataIntegrityViolationException erreurBase = new DataIntegrityViolationException("contrainte unique");
        when(repo.saveAndFlush(any(Utilisateur.class))).thenThrow(erreurBase);

        assertThatThrownBy(() -> service.inscrire(demande(Role.CLIENT, null)))
                .isSameAs(erreurBase);

        verify(keycloak).supprimerUtilisateur(KEYCLOAK_ID);
    }

    @Test
    @DisplayName("Si l'attribution du rôle échoue, le compte Keycloak est aussi supprimé")
    void compensationSiEchecRole() {
        when(repo.existsByEmail(anyString())).thenReturn(false);
        when(keycloak.creerUtilisateur(anyString(), anyString(), anyString(), anyString(), anyBoolean()))
                .thenReturn(KEYCLOAK_ID);
        ResponseStatusException erreurKeycloak = new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Keycloak KO");
        doThrow(erreurKeycloak).when(keycloak).attribuerRole(KEYCLOAK_ID, "CLIENT");

        assertThatThrownBy(() -> service.inscrire(demande(Role.CLIENT, null)))
                .isSameAs(erreurKeycloak);

        verify(keycloak).supprimerUtilisateur(KEYCLOAK_ID);
        verify(repo, never()).saveAndFlush(any());
    }
}
