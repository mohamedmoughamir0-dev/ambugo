package ma.emsi.ambugo.reservation.service;

import feign.FeignException;
import ma.emsi.ambugo.reservation.client.AmbulanceClient;
import ma.emsi.ambugo.reservation.client.DemandeProche;
import ma.emsi.ambugo.reservation.dto.OffreDto;
import ma.emsi.ambugo.reservation.dto.PropositionOffreRequest;
import ma.emsi.ambugo.reservation.model.Offre;
import ma.emsi.ambugo.reservation.model.StatutOffre;
import ma.emsi.ambugo.reservation.repository.OffreRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OffreServiceTest {

    private static final String AMBULANCIER = "kc-ambulancier-1";

    @Mock
    private OffreRepository offres;

    @Mock
    private AmbulanceClient ambulances;

    @InjectMocks
    private OffreService service;

    private static PropositionOffreRequest demande6(String prix) {
        return new PropositionOffreRequest(6L, new BigDecimal(prix), "J'arrive en 10 minutes");
    }

    private static HttpStatusCode statutDe(Throwable e) {
        return ((ResponseStatusException) e).getStatusCode();
    }

    @Test
    @DisplayName("Offre acceptée : prix libre, distance recopiée, statut PROPOSEE, valable 3 minutes")
    void proposer() {
        when(ambulances.demandesProches()).thenReturn(List.of(new DemandeProche(6L, 2.4)));
        when(offres.saveAndFlush(any(Offre.class))).thenAnswer(inv -> {
            Offre o = inv.getArgument(0);
            o.setId(1L);
            o.setDateExpiration(LocalDateTime.now().plusMinutes(Offre.VALIDITE_MINUTES));
            return o;
        });

        OffreDto dto = service.proposer(demande6("450.00"), AMBULANCIER, "Youssef B.");

        assertThat(dto.prix()).isEqualByComparingTo("450");
        assertThat(dto.distanceKm()).isEqualTo(2.4);
        assertThat(dto.nomAmbulancier()).isEqualTo("Youssef B.");
        assertThat(dto.statut()).isEqualTo(StatutOffre.PROPOSEE);
    }

    @Test
    @DisplayName("Refusée (403) si la demande n'a pas été transmise à cet ambulancier")
    void demandeNonProposee() {
        when(ambulances.demandesProches()).thenReturn(List.of(new DemandeProche(9L, 1.0)));

        assertThatThrownBy(() -> service.proposer(demande6("300"), AMBULANCIER, "Youssef B."))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(statutDe(e)).isEqualTo(HttpStatus.FORBIDDEN));
        verify(offres, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Refusée (409) si l'ambulancier a déjà proposé un prix pour cette demande")
    void dejaProposee() {
        when(ambulances.demandesProches()).thenReturn(List.of(new DemandeProche(6L, 2.4)));
        when(offres.existsByDemandeIdAndAmbulancierId(6L, AMBULANCIER)).thenReturn(true);

        assertThatThrownBy(() -> service.proposer(demande6("300"), AMBULANCIER, "Youssef B."))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(statutDe(e)).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    @DisplayName("Refusée (409) si la demande est déjà réservée")
    void dejaReservee() {
        when(ambulances.demandesProches()).thenReturn(List.of(new DemandeProche(6L, 2.4)));
        when(offres.existsByDemandeIdAndStatut(6L, StatutOffre.ACCEPTEE)).thenReturn(true);

        assertThatThrownBy(() -> service.proposer(demande6("300"), AMBULANCIER, "Youssef B."))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(statutDe(e)).isEqualTo(HttpStatus.CONFLICT))
                .hasMessageContaining("déjà réservée");
    }

    @Test
    @DisplayName("503 si ambulance-service ne répond pas")
    void ambulanceServiceIndisponible() {
        when(ambulances.demandesProches()).thenThrow(mock(FeignException.class));

        assertThatThrownBy(() -> service.proposer(demande6("300"), AMBULANCIER, "Youssef B."))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(statutDe(e)).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    @Test
    @DisplayName("Une offre PROPOSEE dont les 3 minutes sont passées s'affiche EXPIREE")
    void offreExpiree() {
        Offre o = new Offre();
        o.setStatut(StatutOffre.PROPOSEE);
        o.setDateExpiration(LocalDateTime.now().minusSeconds(1));

        assertThat(OffreDto.de(o).statut()).isEqualTo(StatutOffre.EXPIREE);
    }
}
