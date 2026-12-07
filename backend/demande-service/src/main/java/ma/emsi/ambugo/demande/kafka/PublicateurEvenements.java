package ma.emsi.ambugo.demande.kafka;

import ma.emsi.ambugo.demande.event.DemandeCreeeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Envoie les événements sur Kafka seulement APRÈS l'enregistrement en base (après le commit).
 * Ainsi, ambulance-service ne reçoit jamais une demande qui n'existe pas en base.
 */
@Component
public class PublicateurEvenements {

    private static final Logger log = LoggerFactory.getLogger(PublicateurEvenements.class);

    private final KafkaTemplate<String, Object> kafka;

    public PublicateurEvenements(KafkaTemplate<String, Object> kafka) {
        this.kafka = kafka;
    }

    @TransactionalEventListener
    public void demandeCreee(DemandeCreeeEvent event) {
        // clé = id de la demande : tous les messages d'une même demande restent dans l'ordre
        kafka.send(DemandeCreeeEvent.TOPIC, String.valueOf(event.demandeId()), event)
                .whenComplete((resultat, erreur) -> {
                    if (erreur != null) {
                        log.error("Échec de l'envoi de demande.creee pour la demande {}", event.demandeId(), erreur);
                    } else {
                        log.info("demande.creee envoyé pour la demande {}", event.demandeId());
                    }
                });
    }
}
