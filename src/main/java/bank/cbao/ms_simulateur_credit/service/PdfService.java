package bank.cbao.ms_simulateur_credit.service;

import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;

/**
 * Contrat du service de génération PDF.
 * Responsabilité unique : convertir les données de simulation en document PDF.
 */
public interface PdfService {

    /**
     * Génère le récapitulatif PDF d'une simulation de crédit.
     *
     * @param request    paramètres saisis par le prospect
     * @param result     résultats calculés (mensualité, tableau d'amortissement, etc.)
     * @param produitNom nom commercial du produit (ex: "Crédit Consommation Sénégal")
     * @return tableau d'octets du document PDF
     */
    byte[] genererRecapitulatifSimulation(
            SimulationRequestDTO request,
            SimulationResultDTO result,
            String produitNom);
}
