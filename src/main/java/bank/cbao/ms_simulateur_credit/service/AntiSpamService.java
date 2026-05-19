package bank.cbao.ms_simulateur_credit.service;

import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;

/**
 * Contrat du service anti-spam pour l'envoi d'emails de simulation.
 * Protège le système contre les abus et la sur-sollicitation du middleware.
 */
public interface AntiSpamService {

    /**
     * Vérifie que l'email n'a pas dépassé la limite d'envois autorisée.
     *
     * @param email adresse du destinataire
     * @throws bank.cbao.ms_simulateur_credit.exception.LimiteEnvoisAtteintException
     *         si la limite horaire est dépassée
     */
    void verifierLimiteEnvoi(String email);

    /**
     * Vérifie que cette simulation n'a pas déjà été envoyée à cet email dans les 24 dernières heures.
     * Clé Redis unique : email + paramètres de simulation (pays, produit, montant, durée, taux).
     *
     * @param email      adresse du destinataire
     * @param simulation paramètres de simulation
     * @throws bank.cbao.ms_simulateur_credit.exception.SimulationDejaPartageException
     *         si la même simulation a déjà été envoyée à cet email
     */
    void verifierDeduplication(String email, SimulationRequestDTO simulation);
}
