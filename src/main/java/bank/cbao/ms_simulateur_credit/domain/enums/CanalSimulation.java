package bank.cbao.ms_simulateur_credit.domain.enums;

/**
 * Canal par lequel la simulation a été soumise.
 * Permet des analyses de performance par canal sans refonte du schéma.
 */
public enum CanalSimulation {

    /** Simulateur public web (itération 1) */
    WEB,

    /** Application mobile (itération future) */
    MOBILE,

    /** Saisie directe par un agent en agence (itération future) */
    AGENCE,

    /** API partenaire externe (itération future) */
    PARTENAIRE
}
