package bank.cbao.ms_simulateur_credit.dto.response.backoffice;

import bank.cbao.ms_simulateur_credit.domain.enums.StatutSimulation;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Élément de liste pour la vue back-office des simulations.
 * Contient les données simulation + prospect en une seule réponse.
 */
public record SimulationListItemDTO(
        Long id,
        String codePays,
        String produitCode,
        String produitNom,
        BigDecimal montant,
        Integer dureeMois,
        BigDecimal montantEcheance,
        BigDecimal tauxSaisi,
        BigDecimal tauxEffectif,
        BigDecimal tauxEndettement,
        Boolean alerteEndettement,
        StatutSimulation statut,
        String canal,
        LocalDateTime dateSimulation,
        // Prospect
        String prospectNom,
        String prospectPrenom,
        String prospectEmail,
        String prospectTelephone,
        String prospectZoneCode,
        String prospectZoneLibelle
) {}
