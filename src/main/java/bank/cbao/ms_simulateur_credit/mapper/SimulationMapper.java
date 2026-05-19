package bank.cbao.ms_simulateur_credit.mapper;

import bank.cbao.ms_simulateur_credit.domain.entity.SimSimulation;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;
import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.config.SimulateurProperties.ProduitConfig;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Mapper manuel pour les simulations.
 * Responsabilité unique : conversion entre DTOs, entités et objets de calcul.
 * Aucune logique métier ici — uniquement du mapping structurel.
 */
@Component
public class SimulationMapper {

    /**
     * Construit l'entité SimSimulation à partir du résultat de calcul
     * et de la configuration produit.
     */
    public SimSimulation toEntity(
            SimulationRequestDTO request,
            SimulationResultDTO result,
            ProduitConfig config) {

        return SimSimulation.builder()
                .codePays(request.codePays().toUpperCase())
                .produitCode(config.getProduitCode())
                .produitNom(config.getProduitNom())
                .methodeCalcul(config.getMethodeCalcul())
                .montant(request.montant())
                .dureeMois(request.dureeMois())
                .tauxSaisi(request.taux())
                .salaire(request.salaire())
                .tauxEffectif(request.taux().add(config.getCoefficientTaxe()))
                .coefficientTaxe(config.getCoefficientTaxe())
                .montantEcheance(result.montantEcheance())
                .montantTotalCredit(result.montantTotalCredit())
                .montantTotalInterets(result.montantTotalInterets())
                .tauxEndettement(result.tauxEndettement())
                .alerteEndettement(result.alerteEndettement())
                .build();
    }

    /**
     * Arrondit un BigDecimal à 2 décimales avec RoundingMode.CEILING
     * (entier supérieur — règle métier CBAO/BCEAO).
     */
    public static BigDecimal arrondir(BigDecimal valeur) {
        return valeur.setScale(2, RoundingMode.CEILING);
    }
}
