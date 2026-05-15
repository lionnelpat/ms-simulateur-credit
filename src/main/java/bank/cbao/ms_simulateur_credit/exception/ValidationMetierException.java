package bank.cbao.ms_simulateur_credit.exception;


import bank.cbao.ms_simulateur_credit.dto.response.ValidationErrorResponseDTO.ErreurChamp;
import lombok.Getter;

import java.util.List;

/**
 * Exception levée lorsque les règles métier de validation ne sont pas respectées.
 * <p>
 * Distincte de {@link org.springframework.web.bind.MethodArgumentNotValidException}
 * qui couvre les violations Bean Validation structurelles (@NotNull, @Size...).
 * </p>
 * <p>
 * Cas d'usage :
 * - montant hors bornes [montant_min, montant_max] du produit
 * - durée hors bornes [duree_min, duree_max] du produit
 * - taux hors plage [taux_nominal_min, taux_nominal_max] du produit
 * - taux effectif dépassant le taux d'usure légal BCEAO
 * </p>
 * Retournée en HTTP 422 Unprocessable Entity.
 */
@Getter
public class ValidationMetierException extends RuntimeException {

    private final List<ErreurChamp> erreurs;

    public ValidationMetierException(List<ErreurChamp> erreurs) {
        super("Erreur de validation métier : " + erreurs.size() + " erreur(s) détectée(s)");
        this.erreurs = erreurs;
    }

    public ValidationMetierException(String champ, String message) {
        this(List.of(new ErreurChamp(champ, message)));
    }
}
