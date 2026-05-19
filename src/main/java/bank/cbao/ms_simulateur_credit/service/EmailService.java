package bank.cbao.ms_simulateur_credit.service;

import bank.cbao.ms_simulateur_credit.dto.email.EmailDTO;

/**
 * Contrat du service d'envoi d'email via le middleware de notification CBAO.
 */
public interface EmailService {

    /**
     * Envoie un email via le middleware de notification.
     *
     * @param emailDTO données de l'email (destination, sujet, corps, source, cc)
     * @throws bank.cbao.ms_simulateur_credit.exception.NotificationException
     *         si le middleware est indisponible ou retourne une erreur
     */
    void envoyer(EmailDTO emailDTO);
}
