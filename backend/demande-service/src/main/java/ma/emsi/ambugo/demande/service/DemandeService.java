package ma.emsi.ambugo.demande.service;

import ma.emsi.ambugo.demande.dto.CreationDemandeRequest;
import ma.emsi.ambugo.demande.dto.DemandeDto;
import ma.emsi.ambugo.demande.event.DemandeCreeeEvent;
import ma.emsi.ambugo.demande.model.DemandeTransport;
import ma.emsi.ambugo.demande.model.StatutDemande;
import ma.emsi.ambugo.demande.repository.DemandeTransportRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class DemandeService {

    private final DemandeTransportRepository repo;
    private final ApplicationEventPublisher evenements;

    public DemandeService(DemandeTransportRepository repo, ApplicationEventPublisher evenements) {
        this.repo = repo;
        this.evenements = evenements;
    }

    /**
     * Le client crée une demande. clientId vient du token (jamais du corps de la requête).
     * L'événement demande.creee part sur Kafka une fois la demande enregistrée (voir PublicateurEvenements).
     */
    @Transactional
    public DemandeDto creer(CreationDemandeRequest req, String clientId) {
        DemandeTransport d = new DemandeTransport();
        d.setClientId(clientId);
        d.setAdresseDepart(req.adresseDepart().trim());
        d.setLatDepart(req.latDepart());
        d.setLngDepart(req.lngDepart());
        d.setAdresseDestination(req.adresseDestination().trim());
        d.setLatDestination(req.latDestination());
        d.setLngDestination(req.lngDestination());
        d.setCliniqueId(req.cliniqueId());
        d.setDateSouhaitee(req.dateSouhaitee());
        d.setTypeTransport(req.typeTransport());
        d.setStatut(StatutDemande.EN_ATTENTE_OFFRES);

        DemandeTransport enregistree = repo.save(d);
        evenements.publishEvent(DemandeCreeeEvent.de(enregistree));
        return DemandeDto.de(enregistree);
    }

    /** Les demandes du client connecté, la plus récente en premier. */
    @Transactional(readOnly = true)
    public List<DemandeDto> mesDemandes(String clientId) {
        return repo.findByClientIdOrderByDateCreationDesc(clientId).stream()
                .map(DemandeDto::de)
                .toList();
    }

    /** Un client ne voit que ses propres demandes ; un ambulancier peut consulter n'importe laquelle. */
    @Transactional(readOnly = true)
    public DemandeDto consulter(Long id, String utilisateurId, boolean estAmbulancier) {
        DemandeTransport d = trouver(id);
        if (!estAmbulancier) {
            verifierProprietaire(d, utilisateurId);
        }
        return DemandeDto.de(d);
    }

    /** Annulation par le client propriétaire, seulement tant qu'aucune offre n'a été acceptée. */
    @Transactional
    public DemandeDto annuler(Long id, String clientId) {
        DemandeTransport d = trouver(id);
        verifierProprietaire(d, clientId);
        if (d.getStatut() != StatutDemande.EN_ATTENTE_OFFRES) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Seule une demande en attente d'offres peut être annulée");
        }
        d.setStatut(StatutDemande.ANNULEE);
        return DemandeDto.de(d);
    }

    private DemandeTransport trouver(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Demande introuvable"));
    }

    private static void verifierProprietaire(DemandeTransport d, String utilisateurId) {
        if (!d.getClientId().equals(utilisateurId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cette demande ne vous appartient pas");
        }
    }
}
