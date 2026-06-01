package bank.cbao.ms_simulateur_credit.service;


import bank.cbao.ms_simulateur_credit.dto.request.PartagerSimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.request.SoumissionRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.response.PartagerSimulationResponseDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SoumissionResponseDTO;

/**
 * Contrat du service principal de simulation.
 * Orchestre la validation métier, le calcul et la persistance.
 */
public interface SimulateurService {

    /**
     * Calcule une simulation des échéances d'un credit sans persistance.
     * <p>
     * Flux :
     * 1. Récupération des paramètres produit
     * 2. Validation métier (bornes, taux d'usure)
     * 3. Calcul (délégué à CalculMoteurService)
     * 4. Retour du résultat
     * </p>
     *
     * @param request paramètres de simulation saisis par le prospect
     * @return résultat calculé avec tableau d'amortissement
     */
    SimulationResultDTO calculerEcheance(SimulationRequestDTO request);

    /**
     * Calcule une simulation de la capacité d'emprunt d'un credit sans persistance.
     * <p>
     * Flux :
     * 1. Récupération des paramètres produit
     * 2. Validation métier (bornes, taux d'usure)
     * 3. Calcul (délégué à CalculMoteurService)
     * 4. Retour du résultat
     * </p>
     *
     * @param request paramètres de simulation saisis par le prospect
     * @return résultat calculé avec tableau d'amortissement
     */
    SimulationResultDTO calculerCapaciteEmprunt(SimulationRequestDTO request);

    /**
     * Soumet une simulation et persiste la demande du prospect.
     * <p>
     * Flux :
     * 1. Recalcul côté serveur (ne jamais faire confiance au client)
     * 2. Persistance atomique SIM_SIMULATION + SIM_PROSPECT
     * 3. Retour de l'identifiant de simulation
     * </p>
     *
     * @param request simulation + coordonnées prospect
     * @return identifiant de simulation et message de confirmation
     */
    SoumissionResponseDTO soumettre(SoumissionRequestDTO request);

    /**
     * Calcule une simulation et génère le récapitulatif PDF téléchargeable.
     *
     * @param request paramètres de simulation saisis par le prospect
     * @return tableau d'octets du document PDF généré
     */
    byte[] genererPdfSimulation(SimulationRequestDTO request);

    /**
     * Envoie le récapitulatif de simulation par email au prospect.
     * <p>
     * Flux :
     * 1. Vérification anti-spam (limite horaire par email via Redis)
     * 2. Recalcul côté serveur
     * 3. Construction du corps HTML avec les coordonnées CBAO
     * 4. Envoi via le middleware de notification
     * </p>
     *
     * @param request email destinataire + paramètres de simulation
     * @return confirmation d'envoi avec l'adresse email utilisée
     */
    PartagerSimulationResponseDTO partager(PartagerSimulationRequestDTO request);
}
