package bank.cbao.ms_simulateur_credit.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration générale de l'application.
 * <p>
 * - ObjectMapper configuré en snake_case pour que les DTOs Java (camelCase)
 *   soient sérialisés en snake_case dans les réponses JSON
 *   (ex: montantEcheance → montant_echeance).
 * - Support des types Java Time (LocalDateTime, etc.)
 * </p>
 */
@Configuration
@EnableConfigurationProperties(SimulateurProperties.class)
public class AppConfig {
}
