package ma.emsi.ambugo.demande.service;

import ma.emsi.ambugo.demande.dto.CreationDemandeRequest;
import ma.emsi.ambugo.demande.dto.DemandeDto;
import ma.emsi.ambugo.demande.event.DemandeCreeeEvent;
import ma.emsi.ambugo.demande.model.DemandeTransport;
import ma.emsi.ambugo.demande.model.StatutDemande;
import ma.emsi.ambugo.demande.model.TypeTransport;
import ma.emsi.ambugo.demande.repository.DemandeTransportRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DemandeServiceTest {

    private static final String CLIENT = "kc-client-1";
    private static final String AUTRE_CLIENT = "kc-client-2";
    private static final String AMBULANCIER = "kc-ambulancier-1";

    @Mock
    private DemandeTransportRepository repo;

    @Mock
    private ApplicationEventPublisher evenements;

    @InjectMocks
    private DemandeService service;

    private static CreationDemandeRequest requete(Long cliniqueId) {
        return new CreationDemandeRequest(
                "  Bd Zerktouni, Casablanca ", 33.5899, -7.6239,
                "Clinique Al Amal, Casablanca", 33.5731, -7.5898,
                cliniqueId, LocalDateTime.of(2030, 12, 10, 9, 30), TypeTransport.ALLONGE);
    }

    private static DemandeTransport demande(Long id, String clientId, StatutDemande statut) {
        DemandeTransport d = new DemandeTransport();
        d.setId(id);
        d.setClientId(clientId);
        d.setAdresseDepart("Départ");
        d.setAdresseDestination("Destination");
        d.setTypeTransport(TypeTransport.ASSIS);
        d.setStatut(statut);
        return d;
    }

    private static HttpStatusCode statutDe(Throwable e) {
        return ((ResponseStatusException) e).getStatusCode();
    }

    @Test
    @DisplayName("Création : client pris dans le token, statut EN_ATTENTE_OFFRES, événement demande.creee publié")
    void creation() {
        when(repo.save(any(DemandeTransport.class))).thenAnswer(inv -> {
            DemandeTransport d = inv.getArgument(0);
            d.setId(12L);
            return d;
        });

        DemandeDto dto = service.creer(requete(3L), CLIENT);

        assertThat(dto.id()).isEqualTo(12L);
        assertThat(dto.clientId()).isEqualTo(CLIENT);
        assertThat(dto.statut()).isEqualTo(StatutDemande.EN_ATTENTE_OFFRES);
        assertThat(dto.adresseDepart()).isEqualTo("Bd Zerktouni, Casablanca");

        ArgumentCaptor<DemandeCreeeEvent> event = ArgumentCaptor.forClass(DemandeCreeeEvent.class);
        verify(evenements).publishEvent(event.capture());
        assertThat(event.getValue().demandeId()).isEqualTo(12L);
        assertThat(event.getValue().clientId()).isEqualTo(CLIENT);
        assertThat(event.getValue().depart().lat()).isEqualTo(33.5899);
        assertThat(event.getValue().destination().adresse()).isEqualTo("Clinique Al Amal, Casablanca");
        assertThat(event.getValue().cliniqueId()).isEqualTo(3L);
        assertThat(event.getValue().typeTransport()).isEqualTo(TypeTransport.ALLONGE);
    }

    @Test
    @DisplayName("Création sans clinique : cliniqueId vaut null dans l'événement")
    void creationSansClinique() {
        when(repo.save(any(DemandeTransport.class))).thenAnswer(inv -> inv.getArgument(0));

        service.creer(requete(null), CLIENT);

        ArgumentCaptor<DemandeCreeeEvent> event = ArgumentCaptor.forClass(DemandeCreeeEvent.class);
        verify(evenements).publishEvent(event.capture());
        assertThat(event.getValue().cliniqueId()).isNull();
    }

    @Test
    @DisplayName("Mes demandes : seulement celles du client connecté")
    void mesDemandes() {
        when(repo.findByClientIdOrderByDateCreationDesc(CLIENT))
                .thenReturn(List.of(demande(2L, CLIENT, StatutDemande.EN_ATTENTE_OFFRES),
                                    demande(1L, CLIENT, StatutDemande.ANNULEE)));

        List<DemandeDto> liste = service.mesDemandes(CLIENT);

        assertThat(liste).extracting(DemandeDto::id).containsExactly(2L, 1L);
    }

    @Test
    @DisplayName("Consultation : le client propriétaire voit sa demande")
    void consultationProprietaire() {
        when(repo.findById(5L)).thenReturn(Optional.of(demande(5L, CLIENT, StatutDemande.EN_ATTENTE_OFFRES)));

        assertThat(service.consulter(5L, CLIENT, false).id()).isEqualTo(5L);
    }

    @Test
    @DisplayName("Consultation : un autre client reçoit 403")
    void consultationAutreClient() {
        when(repo.findById(5L)).thenReturn(Optional.of(demande(5L, CLIENT, StatutDemande.EN_ATTENTE_OFFRES)));

        assertThatThrownBy(() -> service.consulter(5L, AUTRE_CLIENT, false))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(statutDe(e)).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    @DisplayName("Consultation : un ambulancier peut voir la demande d'un client")
    void consultationAmbulancier() {
        when(repo.findById(5L)).thenReturn(Optional.of(demande(5L, CLIENT, StatutDemande.EN_ATTENTE_OFFRES)));

        assertThat(service.consulter(5L, AMBULANCIER, true).id()).isEqualTo(5L);
    }

    @Test
    @DisplayName("Consultation : demande inexistante → 404")
    void consultationIntrouvable() {
        when(repo.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.consulter(99L, CLIENT, false))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(statutDe(e)).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    @DisplayName("Annulation : une demande en attente d'offres passe à ANNULEE")
    void annulation() {
        DemandeTransport d = demande(5L, CLIENT, StatutDemande.EN_ATTENTE_OFFRES);
        when(repo.findById(5L)).thenReturn(Optional.of(d));

        DemandeDto dto = service.annuler(5L, CLIENT);

        assertThat(dto.statut()).isEqualTo(StatutDemande.ANNULEE);
        assertThat(d.getStatut()).isEqualTo(StatutDemande.ANNULEE);
    }

    @Test
    @DisplayName("Annulation : refusée (409) si la demande est déjà confirmée")
    void annulationDejaConfirmee() {
        DemandeTransport d = demande(5L, CLIENT, StatutDemande.CONFIRMEE);
        when(repo.findById(5L)).thenReturn(Optional.of(d));

        assertThatThrownBy(() -> service.annuler(5L, CLIENT))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(statutDe(e)).isEqualTo(HttpStatus.CONFLICT))
                .hasMessageContaining("en attente d'offres");
        assertThat(d.getStatut()).isEqualTo(StatutDemande.CONFIRMEE);
    }

    @Test
    @DisplayName("Annulation : refusée (403) si la demande appartient à un autre client")
    void annulationAutreClient() {
        DemandeTransport d = demande(5L, CLIENT, StatutDemande.EN_ATTENTE_OFFRES);
        when(repo.findById(5L)).thenReturn(Optional.of(d));

        assertThatThrownBy(() -> service.annuler(5L, AUTRE_CLIENT))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(statutDe(e)).isEqualTo(HttpStatus.FORBIDDEN));
        assertThat(d.getStatut()).isEqualTo(StatutDemande.EN_ATTENTE_OFFRES);
    }
}
