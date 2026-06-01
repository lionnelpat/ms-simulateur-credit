package bank.cbao.ms_simulateur_credit.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Origines CORS autorisées — configurées dans Consul KV sous la clé {@code cors.allowed-origins}.
 * <p>
 * Rechargeables à chaud via Consul Watch sans redéploiement.
 * </p>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "cors")
public class CorsProperties {

    /**
     * Liste des origines autorisées à appeler l'API.
     * Supports les URLs complètes (schéma + hôte + port).
     * Exemple : http://localhost:4200, https://app.cbao.sn
     */
    private List<String> allowedOrigins = new ArrayList<>();
}
