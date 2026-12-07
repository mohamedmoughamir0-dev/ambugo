package ma.emsi.ambugo.demande.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.emsi.ambugo.demande.event.DemandeCreeeEvent;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JsonSerializer;

@Configuration
public class KafkaConfig {

    /**
     * Envoi en JSON avec l'ObjectMapper de Spring Boot, pour que les dates partent au format
     * "2026-12-10T09:30:00" comme dans le contrat (et pas en tableau [2026,12,10,9,30]).
     * Pas d'en-tête de type Java : ambulance-service a sa propre classe, dans un autre package.
     */
    @Bean
    ProducerFactory<String, Object> producerFactory(KafkaProperties proprietes, ObjectMapper objectMapper) {
        JsonSerializer<Object> json = new JsonSerializer<>(objectMapper);
        json.setAddTypeInfo(false);
        return new DefaultKafkaProducerFactory<>(proprietes.buildProducerProperties(null), new StringSerializer(), json);
    }

    @Bean
    KafkaTemplate<String, Object> kafkaTemplate(ProducerFactory<String, Object> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }

    /** Crée le topic au démarrage s'il n'existe pas encore. */
    @Bean
    NewTopic topicDemandeCreee() {
        return TopicBuilder.name(DemandeCreeeEvent.TOPIC).partitions(1).replicas(1).build();
    }
}
