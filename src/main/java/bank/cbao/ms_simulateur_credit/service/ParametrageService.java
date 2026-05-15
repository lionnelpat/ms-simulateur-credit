package bank.cbao.ms_simulateur_credit.service;

import bank.cbao.ms_simulateur_credit.config.SimulateurProperties.ProduitConfig;

/**
 * Contrat du service de paramétrage produit.
 * <p>
 * Itération 1 : lit depuis application.yml via SimulateurProperties.
 * Itération 2 : lira depuis Redis (clé digicred:sim:params:produit:{pays}:{code})
 * avec fallback HTTP vers ms-backoffice-credit.
 * </p>
 * Le reste du code ne sait pas d'où viennent les paramètres —
 * uniquement via cette interface.
 */
public interface ParametrageService {

    /**
     * Retourne la configuration d'un produit pour un pays donné.
     *
     * @param codePays    code ISO du pays (ex: "SN")
     * @param produitCode code du produit (ex: "CRED_CONSO_SN")
     * @return configuration du produit
     * @throws bank.cbao.ms_simulateur_credit.exception.ParametrageIndisponibleException
     *         si le produit est introuvable ou indisponible
     */
    ProduitConfig getParametresProduit(String codePays, String produitCode);
}
