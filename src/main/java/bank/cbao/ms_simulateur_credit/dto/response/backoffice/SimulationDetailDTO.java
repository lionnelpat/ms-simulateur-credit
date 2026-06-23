package bank.cbao.ms_simulateur_credit.dto.response.backoffice;

import bank.cbao.ms_simulateur_credit.domain.enums.CanalSimulation;
import bank.cbao.ms_simulateur_credit.domain.enums.StatutSimulation;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Détail complet d'une simulation pour le back-office.
 * Inclus tous les paramètres de calcul et les données prospect.
 */
public record SimulationDetailDTO(
        Long id,
        String codePays,
        String produitCode,
        String produitNom,
        String methodeCalcul,
        BigDecimal montant,
        Integer dureeMois,
        BigDecimal tauxSaisi,
        BigDecimal coefficientTaxe,
        BigDecimal tauxEffectif,
        BigDecimal montantEcheance,
        BigDecimal montantTotalCredit,
        BigDecimal montantTotalInterets,
        BigDecimal salaire,
        BigDecimal tauxEndettement,
        Boolean alerteEndettement,
        StatutSimulation statut,
        CanalSimulation canal,
        LocalDateTime dateSimulation,
        ProspectDetailDTO prospect
) {
    public record ProspectDetailDTO(
            Long id,
            String nom,
            String prenom,
            String email,
            String telephone,
            String zoneCode,
            String zoneLibelle,
            LocalDateTime dateContact
    ) {}
}
