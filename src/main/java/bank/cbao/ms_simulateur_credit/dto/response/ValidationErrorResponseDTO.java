package bank.cbao.ms_simulateur_credit.dto.response;

import java.util.List;

/**
 * Réponse retournée en cas d'erreur de validation métier (HTTP 422).
 *
 * Exemple :
 * {
 *   "code": "VALIDATION_ERROR",
 *   "errors": [
 *     { "champ": "montant", "message": "Le montant dépasse le plafond autorisé de 5 000 000 FCFA" }
 *   ]
 * }
 */
public record ValidationErrorResponseDTO(

        String code,
        List<ErreurChamp> errors

) {

    /**
     * Représente une erreur de validation sur un champ spécifique.
     *
     * @param champ   nom du champ en erreur (ex: "montant", "duree_mois")
     * @param message message explicite lisible par le prospect
     */
    public record ErreurChamp(String champ, String message) {}

    /** Factory method pour construire une réponse d'erreur de validation */
    public static ValidationErrorResponseDTO of(List<ErreurChamp> errors) {
        return new ValidationErrorResponseDTO("VALIDATION_ERROR", errors);
    }
}
