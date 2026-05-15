package bank.cbao.ms_simulateur_credit.domain.enums;

/**
 * Cycle de vie d'une simulation soumise.
 * Géré par le back-office après réception de la demande prospect.
 */
public enum StatutSimulation {

    /** État initial à la soumission du formulaire prospect */
    SOUMISE,

    /** Un conseiller a pris en charge le dossier */
    EN_COURS,

    /** Le dossier a été instruit (accordé ou refusé) */
    TRAITEE,

    /** Le prospect est injoignable ou a annulé sa demande */
    ANNULEE
}
