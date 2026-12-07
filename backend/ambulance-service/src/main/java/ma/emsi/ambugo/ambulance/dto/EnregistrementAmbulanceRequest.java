package ma.emsi.ambugo.ambulance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import ma.emsi.ambugo.ambulance.model.TypeTransport;

/**
 * Corps de POST /api/ambulances/moi. Pas d'ambulancierId : il est pris dans le token.
 * Immatriculation marocaine, ex. "12345-A-6" (chiffres, lettres latines ou arabes, tirets, espaces).
 */
public record EnregistrementAmbulanceRequest(
        @NotBlank(message = "L'immatriculation est obligatoire")
        @Pattern(regexp = "^[0-9A-Za-z\\u0600-\\u06FF\\- ]{3,20}$",
                 message = "Immatriculation invalide (ex. 12345-A-6)") String immatriculation,

        @NotNull(message = "Le type d'ambulance est obligatoire") TypeTransport type
) {}
