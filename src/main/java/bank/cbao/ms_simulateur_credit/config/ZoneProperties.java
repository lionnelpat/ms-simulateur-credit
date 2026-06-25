package bank.cbao.ms_simulateur_credit.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration du service externe de zones/agences.
 *
 * <pre>
 * zones:
 *   base-url: http://ms-bo-credit:8082
 *   endpoint: /api/v1/zones
 *   timeout-seconds: 10
 * </pre>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "zones")
public class ZoneProperties {

    /** URL de base du microservice ms-bo-credit (ex: http://ms-bo-credit:8082). */
    private String baseUrl;

    /** Chemin de l'endpoint zones/agences. */
    private String endpoint = "/api/v1/zones";

    /** Timeout HTTP en secondes. */
    private int timeoutSeconds = 10;
}
