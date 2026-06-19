package bank.cbao.ms_simulateur_credit.service;

import bank.cbao.ms_simulateur_credit.config.SimulateurProperties.ProduitConfig;
import bank.cbao.ms_simulateur_credit.dto.response.ProduitCatalogueDTO;

import java.util.List;
import java.util.Optional;

/**
 * Contrat du service de catalogue produits.
 *
 * <p>Responsabilités :</p>
 * <ul>
 *   <li>Charger les produits depuis l'API externe ms-parametrage</li>
 *   <li>Les indexer dans Redis pour accès rapide</li>
 *   <li>Exposer la liste formatée au frontend</li>
 *   <li>Fournir les configs internes à {@link ParametrageService}</li>
 * </ul>
 */
public interface CatalogueService {

    /**
     * Charge (ou recharge) les produits depuis l'API externe et les stocke dans Redis.
     * Appelé au démarrage par {@code CatalogueInitializer}.
     * Peut être rappelé manuellement pour forcer un rafraîchissement.
     */
    void chargerProduits();

    /**
     * Retourne la liste des produits formatée pour le client frontend.
     * Source : Redis. Liste vide si le cache est absent.
     */
    List<ProduitCatalogueDTO> getProduits();

    /**
     * Retourne la configuration interne d'un produit pour le moteur de calcul.
     * Source : Redis. Empty si le produit est inconnu.
     *
     * @param codePays    code ISO pays (ex: "SN")
     * @param produitCode code produit (ex: "CRED_CONSO_SN")
     */
    Optional<ProduitConfig> getProduitConfig(String codePays, String produitCode);
}
