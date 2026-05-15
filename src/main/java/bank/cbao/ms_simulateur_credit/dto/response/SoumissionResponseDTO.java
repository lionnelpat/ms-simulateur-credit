package bank.cbao.ms_simulateur_credit.dto.response;

import lombok.Builder;

/**
 * Réponse de la soumission d'une simulation avec les données prospect.
 */
@Builder
public record SoumissionResponseDTO(

        /** Identifiant de la simulation persistée — référence pour le suivi */
        Long simulationId,

        /** Message de confirmation affiché au prospect */
        String message

) {}
