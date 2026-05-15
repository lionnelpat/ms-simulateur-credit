package bank.cbao.ms_simulateur_credit.dto.response;

import lombok.Builder;

import java.math.BigDecimal;

/**
 * Représente une ligne du tableau d'amortissement.
 * Calculée en mémoire, jamais persistée en base.
 */
@Builder
public record LigneAmortissementDTO(

        /** Numéro de l'échéance (commence à 1) */
        int ligne,

        /** Capital restant dû en début de période */
        BigDecimal capitalDebut,

        /** Intérêts de la période = capital_debut × taux_mensuel */
        BigDecimal interets,

        /** Amortissement = echeance - interets */
        BigDecimal amortissement,

        /** Capital restant dû en fin de période = capital_debut - amortissement */
        BigDecimal capitalFin,

        /** Montant de l'échéance (constant pour AMORTISSEMENT_CONSTANT) */
        BigDecimal echeance

) {}
