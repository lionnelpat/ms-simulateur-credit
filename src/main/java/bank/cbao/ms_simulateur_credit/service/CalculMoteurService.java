package bank.cbao.ms_simulateur_credit.service;


import bank.cbao.ms_simulateur_credit.config.SimulateurProperties.ProduitConfig;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;

import java.math.BigDecimal;

/**
 * Contrat du moteur de calcul de simulation.
 * <p>
 * Responsabilité unique : appliquer la formule financière et retourner
 * les résultats calculés. Aucune I/O (ni base, ni cache, ni réseau).
 * </p>
 * Ce découplage permet de tester le moteur de calcul de façon totalement
 * isolée, sans aucune dépendance d'infrastructure.
 */
public interface CalculMoteurService {

    /**
     * Calcule la simulation complète à partir des paramètres saisis.
     *
     * <p>Formule appliquée (validée par le métier CBAO) :</p>
     * <pre>
     *   t = taux_effectif_annuel / 12 / 100
     *   M = C × t / (1 − (1+t)^(−n))
     * </pre>
     *
     * @param capital      montant emprunté en FCFA
     * @param dureeMois    durée de remboursement en mois
     * @param tauxSaisi    taux nominal annuel HT saisi par le prospect
     * @param salaire      salaire net mensuel pour calcul du taux d'endettement
     * @param config       configuration du produit (coefficient, seuil endettement)
     * @return résultat complet avec tableau d'amortissement
     */
    SimulationResultDTO calculerEcheance(
            BigDecimal capital,
            int dureeMois,
            BigDecimal tauxSaisi,
            BigDecimal salaire,
            ProduitConfig config
    );


    /**
     * Calcule la simulation de la capacité d'emprunt à partir des paramètres saisis.
     *
     * <p>Formule appliquée (validée par le métier CBAO) :</p>
     * <pre>
     *   t = taux_effectif_annuel / 12 / 100
     *   M = C × t / (1 − (1+t)^(−n))
     * </pre>
     *
     * @param mensualite   montant de la mensualite à rembourser en FCFA
     * @param dureeMois    durée de remboursement en mois
     * @param tauxSaisi    taux nominal annuel HT saisi par le prospect
     * @param salaire      salaire net mensuel pour calcul du taux d'endettement
     * @param config       configuration du produit (coefficient, seuil endettement)
     * @return résultat complet avec tableau d'amortissement
     */
    SimulationResultDTO calculerCapaciteEmprunt(
            BigDecimal mensualite,
            int dureeMois,
            BigDecimal tauxSaisi,
            BigDecimal salaire,
            ProduitConfig config
    );
}
