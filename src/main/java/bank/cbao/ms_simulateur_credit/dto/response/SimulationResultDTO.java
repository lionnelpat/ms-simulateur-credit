package bank.cbao.ms_simulateur_credit.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;

import java.math.BigDecimal;
import java.util.List;

/**
 * Résultat d'un calcul de simulation retourné au prospect.
 * Contient les données affichées à l'écran + le tableau d'amortissement complet.
 */
@Builder
public record SimulationResultDTO(

        /** Mensualité calculée en FCFA, arrondie à l'entier supérieur */
        BigDecimal montantEcheance,

        /** Total remboursé sur la durée = montant_echeance × duree_mois */
        BigDecimal montantTotalCredit,

        /** Coût total des intérêts = montant_total_credit - capital */
        BigDecimal montantTotalInterets,

        /** Taux effectif appliqué = taux_saisi + coefficient_taxe */
        BigDecimal tauxEffectif,

        /** Taux d'endettement en % = (montant_echeance / salaire) × 100 */
        BigDecimal tauxEndettement,

        /**
         * true si le taux d'endettement dépasse le seuil configuré (défaut 33%).
         * Non bloquant — le prospect peut continuer sa simulation.
         */
        @JsonProperty("alerte_endettement")
        boolean alerteEndettement,

        /** Tableau d'amortissement complet (n lignes pour n mois) */
        List<LigneAmortissementDTO> tableauAmortissement

) {}
