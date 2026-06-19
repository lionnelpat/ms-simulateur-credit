package bank.cbao.ms_simulateur_credit.dto.response;

import lombok.Builder;

import java.math.BigDecimal;

/**
 * Produit exposé au client frontend via GET /api/v1/simulations/produits.
 * Ne contient que les données utiles à l'affichage du simulateur.
 */
@Builder
public record ProduitCatalogueDTO(

        String code,
        String codePays,
        String libellePays,
        String libelle,

        BigDecimal montantMin,
        BigDecimal montantMax,

        int dureeMinMois,
        int dureeMaxMois,

        BigDecimal tauxNominalMin,
        BigDecimal tauxNominalMax,
        BigDecimal tauxNominalDefaut

) {}
