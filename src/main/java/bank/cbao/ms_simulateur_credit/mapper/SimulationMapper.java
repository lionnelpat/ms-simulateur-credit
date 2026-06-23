package bank.cbao.ms_simulateur_credit.mapper;

import bank.cbao.ms_simulateur_credit.config.SimulateurProperties.ProduitConfig;
import bank.cbao.ms_simulateur_credit.domain.entity.SimSimulation;
import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class SimulationMapper {

    /** Pour soumettre() — simulation avec prospect (montant = request.montant). */
    public SimSimulation toEntity(
            SimulationRequestDTO request,
            SimulationResultDTO result,
            ProduitConfig config) {

        return buildEntity(
                request.codePays(), request.taux(), request.dureeMois(),
                request.montant(), request.salaire(), config, result);
    }

    /** Pour calculer-echeance() anonyme — idem soumettre mais sans prospect. */
    public SimSimulation toEntityAnonymeEcheance(
            SimulationRequestDTO request,
            SimulationResultDTO result,
            ProduitConfig config) {

        return buildEntity(
                request.codePays(), request.taux(), request.dureeMois(),
                request.montant(), request.salaire(), config, result);
    }

    /** Pour calculer-capacite-emprunt() anonyme — montant capital déduit du résultat. */
    public SimSimulation toEntityAnonymeCapacite(
            SimulationRequestDTO request,
            SimulationResultDTO result,
            ProduitConfig config) {

        BigDecimal capital = result.montantTotalCredit().subtract(result.montantTotalInterets());

        return buildEntity(
                request.codePays(), request.taux(), request.dureeMois(),
                capital, request.salaire(), config, result);
    }

    private SimSimulation buildEntity(
            String codePays,
            BigDecimal taux,
            int dureeMois,
            BigDecimal montant,
            BigDecimal salaire,
            ProduitConfig config,
            SimulationResultDTO result) {

        return SimSimulation.builder()
                .codePays(codePays.toUpperCase())
                .produitCode(config.getProduitCode())
                .produitNom(config.getProduitNom())
                .methodeCalcul(config.getMethodeCalcul())
                .montant(montant)
                .dureeMois(dureeMois)
                .tauxSaisi(taux)
                .salaire(salaire)
                .tauxEffectif(taux.add(config.getCoefficientTaxe()))
                .coefficientTaxe(config.getCoefficientTaxe())
                .montantEcheance(result.montantEcheance())
                .montantTotalCredit(result.montantTotalCredit())
                .montantTotalInterets(result.montantTotalInterets())
                .tauxEndettement(result.tauxEndettement())
                .alerteEndettement(result.alerteEndettement())
                .build();
    }

    public static BigDecimal arrondir(BigDecimal valeur) {
        return valeur.setScale(2, RoundingMode.CEILING);
    }
}
