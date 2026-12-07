package ma.emsi.ambugo.demande.dto;

import jakarta.validation.constraints.*;
import ma.emsi.ambugo.demande.model.TypeTransport;

import java.time.LocalDateTime;

/**
 * Corps de POST /api/demandes. Il n'y a volontairement pas de clientId :
 * le client est toujours pris dans le token.
 */
public record CreationDemandeRequest(
        @NotBlank(message = "L'adresse de départ est obligatoire")
        @Size(max = 255, message = "L'adresse de départ est trop longue") String adresseDepart,
        @NotNull(message = "La position de départ est obligatoire")
        @DecimalMin(value = "-90", message = "Latitude de départ invalide")
        @DecimalMax(value = "90", message = "Latitude de départ invalide") Double latDepart,
        @NotNull(message = "La position de départ est obligatoire")
        @DecimalMin(value = "-180", message = "Longitude de départ invalide")
        @DecimalMax(value = "180", message = "Longitude de départ invalide") Double lngDepart,

        @NotBlank(message = "L'adresse de destination est obligatoire")
        @Size(max = 255, message = "L'adresse de destination est trop longue") String adresseDestination,
        @NotNull(message = "La position de destination est obligatoire")
        @DecimalMin(value = "-90", message = "Latitude de destination invalide")
        @DecimalMax(value = "90", message = "Latitude de destination invalide") Double latDestination,
        @NotNull(message = "La position de destination est obligatoire")
        @DecimalMin(value = "-180", message = "Longitude de destination invalide")
        @DecimalMax(value = "180", message = "Longitude de destination invalide") Double lngDestination,

        /* Facultatif : seulement si la destination est une clinique AmbuGo. */
        Long cliniqueId,

        @NotNull(message = "La date souhaitée est obligatoire")
        @Future(message = "La date souhaitée doit être dans le futur") LocalDateTime dateSouhaitee,

        @NotNull(message = "Le type de transport est obligatoire") TypeTransport typeTransport
) {}
