package bank.cbao.ms_simulateur_credit.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * Configuration du service externe de catalogue produits.
 *
 * <pre>
 * catalogue:
 *   base-url: http://ms-bo-credit:8082
 *   endpoint: /api/v1/types-credit
 *   timeout-seconds: 10
 *   defaults:
 *     methode-calcul: AMORTISSEMENT_CONSTANT
 *     taux-endettement-max: 33.0
 *     taux-usure-applique: 15.0
 *     coefficient-taxe: 0.0
 * </pre>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "catalogue")
public class CatalogueProperties {

    /** URL de base du microservice de paramétrage (ex: http://ms-parametrage:8083). */
    private String baseUrl;

    /** Chemin de l'endpoint produits. */
    private String endpoint = "/api/v1/types-credit";

    /** Timeout HTTP en secondes. */
    private int timeoutSeconds = 10;

    /** Valeurs par défaut pour les champs absents de l'API externe. */
    private Defaults defaults = new Defaults();

    @Getter
    @Setter
    public static class Defaults {

        /** Méthode de calcul appliquée à tous les produits. */
        private String methodeCalcul = "AMORTISSEMENT_CONSTANT";

        /** Seuil BCEAO d'endettement (%). */
        private BigDecimal tauxEndettementMax = new BigDecimal("33.0");

        /** Taux d'usure légal appliqué (%). */
        private BigDecimal tauxUsureApplique = new BigDecimal("15.0");

        /** Coefficient de majoration fiscale par défaut si absent dans l'API. */
        private BigDecimal coefficientTaxe = BigDecimal.ZERO;
    }
}
