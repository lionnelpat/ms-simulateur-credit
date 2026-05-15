package bank.cbao.ms_simulateur_credit.exception;

/**
 * Exception levée lorsque les paramètres d'un produit sont introuvables.
 * <p>
 * Cas d'usage :
 * - Le produit demandé n'existe pas dans la configuration (application.yml)
 * - La clé Redis est absente ET le fallback vers ms-backoffice-credit a échoué
 * </p>
 * Retournée en HTTP 503 Service Unavailable.
 */
public class ParametrageIndisponibleException extends RuntimeException {

    public ParametrageIndisponibleException(String codePays, String produitCode) {
        super(String.format(
                "Paramétrage introuvable pour le produit '%s' dans le pays '%s'. " +
                        "Vérifiez que le produit est actif et correctement configuré.",
                produitCode, codePays
        ));
    }

    public ParametrageIndisponibleException(String message, Throwable cause) {
        super(message, cause);
    }
}
