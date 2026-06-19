package bank.cbao.ms_simulateur_credit.startup;

import bank.cbao.ms_simulateur_credit.service.CatalogueService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Charge le catalogue produits dans Redis au démarrage de l'application.
 *
 * <p>S'exécute après l'initialisation du contexte Spring et avant que
 * le serveur n'accepte les premières requêtes HTTP.</p>
 *
 * <p>En cas d'échec (service externe inaccessible), le démarrage
 * continue — le cache Redis existant est conservé ou le fallback
 * {@code SimulateurProperties} prend le relais dans {@code ParametrageService}.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CatalogueInitializer implements ApplicationRunner {

    private final CatalogueService catalogueService;

    @Override
    public void run(ApplicationArguments args) {
        log.info("Initialisation du catalogue produits...");
        try {
            catalogueService.chargerProduits();
        } catch (Exception e) {
            log.error("Échec du chargement initial du catalogue — l'application démarre avec le cache existant", e);
        }
    }
}
