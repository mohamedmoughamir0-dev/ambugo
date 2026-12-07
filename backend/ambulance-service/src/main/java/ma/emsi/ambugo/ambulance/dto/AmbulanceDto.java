package ma.emsi.ambugo.ambulance.dto;

import ma.emsi.ambugo.ambulance.model.Ambulance;
import ma.emsi.ambugo.ambulance.model.TypeTransport;

import java.time.LocalDateTime;

public record AmbulanceDto(
        Long id,
        String immatriculation,
        TypeTransport type,
        boolean disponible,
        Double lat,
        Double lng,
        LocalDateTime datePosition,
        LocalDateTime dateCreation
) {
    public static AmbulanceDto de(Ambulance a) {
        return new AmbulanceDto(a.getId(), a.getImmatriculation(), a.getType(), a.isDisponible(),
                a.getLat(), a.getLng(), a.getDatePosition(), a.getDateCreation());
    }
}
