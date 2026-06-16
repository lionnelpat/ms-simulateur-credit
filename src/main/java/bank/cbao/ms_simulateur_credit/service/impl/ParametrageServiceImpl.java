package bank.cbao.ms_simulateur_credit.service.impl;


import bank.cbao.ms_simulateur_credit.config.SimulateurProperties;
import bank.cbao.ms_simulateur_credit.config.SimulateurProperties.ProduitConfig;
import bank.cbao.ms_simulateur_credit.exception.ParametrageIndisponibleException;
import bank.cbao.ms_simulateur_credit.service.ParametrageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Implémentation itération 1 : lecture depuis application.yml.
 * <p>
 * Itération 2 : cette classe sera remplacée par une implémentation
 * lisant depuis Redis avec fallback HTTP vers ms-backoffice-credit.
 * L'interface ParametrageService garantit que le reste du code
 * n'aura pas besoin de changer.
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ParametrageServiceImpl implements ParametrageService {

    private final SimulateurProperties properties;

    @Override
    public ProduitConfig getParametresProduit(String codePays, String produitCode) {
        log.debug("Récupération paramètres produit — pays={}, produit={}", codePays, produitCode);

        // Replace to fetch from Redis in iteration 2, with fallback to HTTP call to ms-backoffice-credit

        ProduitConfig config = properties.findProduit(codePays, produitCode);

        if (config == null) {
            log.error("Produit introuvable dans la configuration — pays={}, produit={}",
                    codePays, produitCode);
            throw new ParametrageIndisponibleException(codePays, produitCode);
        }

        return config;
    }
}
