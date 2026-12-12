package ma.emsi.ambugo.reservation.service;

import feign.FeignException;
import ma.emsi.ambugo.reservation.client.AmbulanceClient;
import ma.emsi.ambugo.reservation.client.DemandeProche;
import ma.emsi.ambugo.reservation.dto.OffreDto;
import ma.emsi.ambugo.reservation.dto.PropositionOffreRequest;
import ma.emsi.ambugo.reservation.model.Offre;
import ma.emsi.ambugo.reservation.model.StatutOffre;
import ma.emsi.ambugo.reservation.repository.OffreRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * AMB-30 : l'ambulancier propose librement son prix pour une demande.
 * Règles (rapport, section 4.4.3) :
 *  - seulement pour une demande qui lui a été transmise (ambulance-service, AMB-28) ;
 *  - une seule offre par ambulancier et par demande ;
 *  - pas d'offre sur une demande déjà réservée ;
 *  - l'offre est valable 3 minutes.
 */
@Service
public class OffreService {

    private final OffreRepository offres;
    private final AmbulanceClient ambulances;

    public OffreService(OffreRepository offres, AmbulanceClient ambulances) {
        this.offres = offres;
        this.ambulances = ambulances;
    }

    @Transactional
    public OffreDto proposer(PropositionOffreRequest req, String ambulancierId, String nomAmbulancier) {
        DemandeProche demande = demandeProposee(req.demandeId());

        if (offres.existsByDemandeIdAndStatut(req.demandeId(), StatutOffre.ACCEPTEE)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette demande est déjà réservée");
        }
        if (offres.existsByDemandeIdAndAmbulancierId(req.demandeId(), ambulancierId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vous avez déjà proposé un prix pour cette demande");
        }

        Offre o = new Offre();
        o.setDemandeId(req.demandeId());
        o.setAmbulancierId(ambulancierId);
        o.setNomAmbulancier(nomAmbulancier);
        o.setPrix(req.prix());
        o.setMessage(req.message() == null || req.message().isBlank() ? null : req.message().trim());
        o.setDistanceKm(demande.distanceKm());
        o.setStatut(StatutOffre.PROPOSEE);
        try {
            return OffreDto.de(offres.saveAndFlush(o));
        } catch (DataIntegrityViolationException e) {
            // deux clics en même temps : la contrainte UNIQUE (demande, ambulancier) tranche
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vous avez déjà proposé un prix pour cette demande");
        }
    }

    /** Les offres envoyées par l'ambulancier connecté, les plus récentes d'abord. */
    @Transactional(readOnly = true)
    public List<OffreDto> mesOffres(String ambulancierId) {
        return offres.findByAmbulancierIdOrderByDateCreationDesc(ambulancierId).stream().map(OffreDto::de).toList();
    }

    /** Vérifie auprès d'ambulance-service que la demande a bien été transmise à cet ambulancier. */
    private DemandeProche demandeProposee(Long demandeId) {
        List<DemandeProche> proches;
        try {
            proches = ambulances.demandesProches();
        } catch (FeignException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Service des ambulances indisponible, réessayez dans un instant");
        }
        return proches.stream()
                .filter(d -> d.demandeId().equals(demandeId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Cette demande ne vous a pas été proposée"));
    }
}
