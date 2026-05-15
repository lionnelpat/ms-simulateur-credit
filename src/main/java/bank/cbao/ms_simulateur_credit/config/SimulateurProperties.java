package bank.cbao.ms_simulateur_credit.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Paramètres de simulation chargés depuis application.yml.
 * <p>
 * Itération 1 : source = fichier de configuration.
 * Itération 2 : cette classe sera remplacée par une lecture Redis
 * via ParametrageRedisService, sans impact sur les interfaces de service.
 * </p>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "simulateur")
public class SimulateurProperties {

    private List<ProduitConfig> produits = new ArrayList<>();

    /**
     * Recherche la configuration d'un produit par pays et code produit.
     *
     * @param codePays    code ISO du pays (ex: "SN")
     * @param produitCode code du produit (ex: "CRED_CONSO_SN")
     * @return la configuration du produit, ou null si non trouvée
     */
    public ProduitConfig findProduit(String codePays, String produitCode) {
        return produits.stream()
                .filter(p -> p.getCodePays().equalsIgnoreCase(codePays)
                        && p.getProduitCode().equalsIgnoreCase(produitCode))
                .findFirst()
                .orElse(null);
    }

    // =========================================================
    // Classe interne représentant la config d'un produit
    // =========================================================

    @Getter
    @Setter
    public static class ProduitConfig {

        /** Code ISO du pays (ex: SN, BJ, BF, NE) */
        private String codePays;

        /** Code technique du produit (ex: CRED_CONSO_SN) */
        private String produitCode;

        /** Nom commercial du produit */
        private String produitNom;

        /** Méthode de calcul (ex: AMORTISSEMENT_CONSTANT) */
        private String methodeCalcul;

        /** Montant minimum empruntable en FCFA */
        private BigDecimal montantMin;

        /** Montant maximum empruntable en FCFA */
        private BigDecimal montantMax;

        /** Durée minimale en mois */
        private int dureeMinMois;

        /** Durée maximale en mois */
        private int dureeMaxMois;

        /** Taux nominal annuel minimum (HT) */
        private BigDecimal tauxNominalMin;

        /** Taux nominal annuel maximum (HT) */
        private BigDecimal tauxNominalMax;

        /** Taux nominal par défaut pré-rempli dans le simulateur */
        private BigDecimal tauxNominalDefaut;

        /**
         * Coefficient de majoration fiscale/bancaire.
         * taux_effectif = taux_saisi + coefficient_taxe
         * Exemple : 8.0 + 1.17 = 9.17
         */
        private BigDecimal coefficientTaxe;

        /** Taux d'endettement maximum (défaut BCEAO : 33%) */
        private BigDecimal tauxEndettementMax;

        /** Taux d'usure légal applicable — plafond BCEAO */
        private BigDecimal tauxUsureApplique;
    }
}