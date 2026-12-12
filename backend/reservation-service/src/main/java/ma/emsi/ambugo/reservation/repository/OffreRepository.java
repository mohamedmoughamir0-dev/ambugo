package ma.emsi.ambugo.reservation.repository;

import ma.emsi.ambugo.reservation.model.Offre;
import ma.emsi.ambugo.reservation.model.StatutOffre;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OffreRepository extends JpaRepository<Offre, Long> {

    boolean existsByDemandeIdAndAmbulancierId(Long demandeId, String ambulancierId);

    boolean existsByDemandeIdAndStatut(Long demandeId, StatutOffre statut);

    List<Offre> findByAmbulancierIdOrderByDateCreationDesc(String ambulancierId);

    List<Offre> findByDemandeId(Long demandeId);
}
