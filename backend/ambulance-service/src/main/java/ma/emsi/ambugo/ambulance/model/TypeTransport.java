package ma.emsi.ambugo.ambulance.model;

/**
 * Type d'une ambulance, et type de transport d'une demande (mêmes valeurs que demande-service).
 * L'ordre compte : du moins équipé au plus équipé.
 */
public enum TypeTransport {
    ASSIS,
    ALLONGE,
    MEDICALISE
}
