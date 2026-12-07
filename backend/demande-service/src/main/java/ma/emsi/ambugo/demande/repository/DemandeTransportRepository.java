package ma.emsi.ambugo.demande.repository;

import ma.emsi.ambugo.demande.model.DemandeTransport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DemandeTransportRepository extends JpaRepository<DemandeTransport, Long> {

    List<DemandeTransport> findByClientIdOrderByDateCreationDesc(String clientId);
}
