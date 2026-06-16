package bank.cbao.ms_simulateur_credit.service;


import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;

/**
 * Contrat du service de rendu de templates email.
 * Responsabilité unique : produire le corps HTML d'un email
 * à partir d'un template externe et de données métier.
 */
public interface EmailTemplateService {

    /**
     * Construit le corps HTML de l'email de simulation.
     *
     * @param prenom     prénom du destinataire
     * @param nom        nom de famille du destinataire (affiché en majuscules)
     * @param produitNom nom commercial du produit simulé
     * @param request    paramètres de simulation saisis
     * @param result     résultats calculés à afficher
     * @return corps HTML de l'email, prêt à l'envoi
     */
    String construireEmailSimulation(
            String prenom,
            String nom,
            String produitNom,
            SimulationRequestDTO request,
            SimulationResultDTO result
    );
}
