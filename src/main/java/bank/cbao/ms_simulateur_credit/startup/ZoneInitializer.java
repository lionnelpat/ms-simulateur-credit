package bank.cbao.ms_simulateur_credit.startup;

import bank.cbao.ms_simulateur_credit.service.ZoneService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Charge les zones/agences dans Redis au démarrage de l'application.
 *
 * <p>S'exécute après l'initialisation du contexte Spring et avant que
 * le serveur n'accepte les premières requêtes HTTP.</p>
 *
 * <p>En cas d'échec (service externe inaccessible), le démarrage
 * continue — le cache Redis existant est conservé, et {@code ZoneService}
 * retentera un chargement à la demande du frontend si le cache est vide.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ZoneInitializer implements ApplicationRunner {

    private final ZoneService zoneService;

    @Override
    public void run(ApplicationArguments args) {
        log.info("Initialisation des zones/agences...");
        try {
            zoneService.chargerZones();
        } catch (Exception e) {
            log.error("Échec du chargement initial des zones/agences — l'application démarre avec le cache existant", e);
        }
    }
}
