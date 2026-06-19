package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.config.SimulateurProperties;
import bank.cbao.ms_simulateur_credit.config.SimulateurProperties.ProduitConfig;
import bank.cbao.ms_simulateur_credit.exception.ParametrageIndisponibleException;
import bank.cbao.ms_simulateur_credit.service.CatalogueService;
import bank.cbao.ms_simulateur_credit.service.ParametrageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Lecture des paramètres produit avec priorité Redis → fallback YAML.
 *
 * <ol>
 *   <li>Redis (chargé depuis ms-parametrage au démarrage par {@code CatalogueInitializer})</li>
 *   <li>Fallback : {@link SimulateurProperties} (Consul / application.yaml)</li>
 *   <li>Introuvable → {@link ParametrageIndisponibleException}</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ParametrageServiceImpl implements ParametrageService {

    private final CatalogueService catalogueService;
    private final SimulateurProperties properties;

    @Override
    public ProduitConfig getParametresProduit(String codePays, String produitCode) {
        log.debug("Récupération paramètres produit — pays={}, produit={}", codePays, produitCode);

        // 1. Redis (source principale)
        return catalogueService.getProduitConfig(codePays, produitCode)
                .orElseGet(() -> {
                    log.warn("Produit absent de Redis — fallback application.yaml — pays={}, produit={}",
                            codePays, produitCode);

                    // 2. Fallback YAML / Consul
                    ProduitConfig config = properties.findProduit(codePays, produitCode);
                    if (config == null) {
                        log.error("Produit introuvable — pays={}, produit={}", codePays, produitCode);
                        throw new ParametrageIndisponibleException(codePays, produitCode);
                    }
                    return config;
                });
    }
}
