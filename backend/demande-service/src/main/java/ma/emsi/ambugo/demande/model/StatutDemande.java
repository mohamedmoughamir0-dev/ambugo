package ma.emsi.ambugo.demande.model;

/**
 * Cycle de vie d'une demande :
 * EN_ATTENTE_OFFRES → CONFIRMEE (reservation.confirmee) → EN_COURS → TERMINEE (mission.terminee).
 * ANNULEE : le client annule tant qu'aucune offre n'est acceptée.
 */
public enum StatutDemande {
    EN_ATTENTE_OFFRES,
    CONFIRMEE,
    EN_COURS,
    TERMINEE,
    ANNULEE
}
