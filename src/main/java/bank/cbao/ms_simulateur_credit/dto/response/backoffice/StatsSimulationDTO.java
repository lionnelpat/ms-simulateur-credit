package bank.cbao.ms_simulateur_credit.dto.response.backoffice;

import java.math.BigDecimal;
import java.util.List;

/**
 * Statistiques agrégées des simulations pour le tableau de bord back-office.
 */
public record StatsSimulationDTO(
        String codePays,
        long total,
        long soumises,
        long enCours,
        long traitees,
        long annulees,
        long alertesEndettement,
        BigDecimal montantMoyen,
        BigDecimal dureeMoyenneMois,
        BigDecimal tauxEndettementMoyen,
        List<StatProduitDTO> repartitionParProduit
) {
    public record StatProduitDTO(
            String produitCode,
            String produitNom,
            long count
    ) {}
}
