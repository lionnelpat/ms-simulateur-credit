package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.config.SimulateurProperties.ProduitConfig;
import bank.cbao.ms_simulateur_credit.domain.entity.SimProspect;
import bank.cbao.ms_simulateur_credit.domain.entity.SimSimulation;
import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.request.SoumissionRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SoumissionResponseDTO;
import bank.cbao.ms_simulateur_credit.dto.response.ValidationErrorResponseDTO.ErreurChamp;
import bank.cbao.ms_simulateur_credit.exception.ValidationMetierException;
import bank.cbao.ms_simulateur_credit.mapper.ProspectMapper;
import bank.cbao.ms_simulateur_credit.mapper.SimulationMapper;
import bank.cbao.ms_simulateur_credit.repository.SimSimulationRepository;
import bank.cbao.ms_simulateur_credit.service.CalculMoteurService;
import bank.cbao.ms_simulateur_credit.service.ParametrageService;
import bank.cbao.ms_simulateur_credit.service.PdfService;
import bank.cbao.ms_simulateur_credit.service.SimulateurService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Implémentation du service principal de simulation.
 * <p>
 * Orchestre dans l'ordre :
 * 1. Récupération du paramétrage produit
 * 2. Validation métier (bornes, taux d'usure)
 * 3. Calcul (délégué à CalculMoteurService — aucune logique financière ici)
 * 4. Persistance si soumission (atomique via @Transactional)
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SimulateurServiceImpl implements SimulateurService {

    private final ParametrageService parametrageService;
    private final CalculMoteurService calculMoteurService;
    private final SimSimulationRepository simulationRepository;
    private final SimulationMapper simulationMapper;
    private final ProspectMapper prospectMapper;
    private final PdfService pdfService;

    // =========================================================
    // POST /api/v1/simulations/calculer
    // =========================================================

    @Override
    public SimulationResultDTO calculer(SimulationRequestDTO request) {
        log.info("Calcul simulation — pays={}, produit={}, montant={}, durée={} mois",
                request.codePays(), request.produitCode(),
                request.montant(), request.dureeMois());

        ProduitConfig config = parametrageService.getParametresProduit(
                request.codePays(), request.produitCode());

        validerParametresMetier(request, config);

        return calculMoteurService.calculer(
                request.montant(),
                request.dureeMois(),
                request.taux(),
                request.salaire(),
                config
        );
    }

    // =========================================================
    // POST /api/v1/simulations/soumettre
    // =========================================================

    @Override
    @Transactional
    public SoumissionResponseDTO soumettre(SoumissionRequestDTO request) {
        log.info("Soumission simulation — pays={}, produit={}, prospect={}",
                request.simulation().codePays(),
                request.simulation().produitCode(),
                request.prospect().email());

        // Recalcul côté serveur — on ne fait jamais confiance au client
        SimulationResultDTO resultat = calculer(request.simulation());

        // Mapping entité simulation
        ProduitConfig config = parametrageService.getParametresProduit(
                request.simulation().codePays(),
                request.simulation().produitCode());

        SimSimulation simulation = simulationMapper.toEntity(
                request.simulation(), resultat, config);

        // Mapping entité prospect (lié à la simulation)
        SimProspect prospect = prospectMapper.toEntity(request.prospect(), simulation);
        simulation.setProspect(prospect);

        // Persistance atomique
        SimSimulation saved = simulationRepository.save(simulation);

        log.info("Simulation persistée avec succès — id={}", saved.getId());

        return SoumissionResponseDTO.builder()
                .simulationId(saved.getId())
                .message("Votre demande a bien été enregistrée. " +
                        "Un conseiller vous contactera prochainement.")
                .build();
    }

    // =========================================================
    // POST /api/v1/simulations/pdf
    // =========================================================

    @Override
    public byte[] genererPdfSimulation(SimulationRequestDTO request) {
        log.info("Génération PDF simulation — pays={}, produit={}", request.codePays(), request.produitCode());

        ProduitConfig config = parametrageService.getParametresProduit(
                request.codePays(), request.produitCode());

        validerParametresMetier(request, config);

        SimulationResultDTO result = calculMoteurService.calculer(
                request.montant(), request.dureeMois(), request.taux(), request.salaire(), config);

        return pdfService.genererRecapitulatifSimulation(request, result, config.getProduitNom());
    }

    // =========================================================
    // Validation métier
    // =========================================================

    /**
     * Valide les paramètres de simulation contre les bornes du produit.
     * Collecte toutes les erreurs avant de lever l'exception (fail-all, pas fail-fast)
     * pour retourner un maximum d'informations au prospect en un seul appel.
     */
    private void validerParametresMetier(SimulationRequestDTO request, ProduitConfig config) {
        List<ErreurChamp> erreurs = new ArrayList<>();

        // Validation du montant
        if (request.montant().compareTo(config.getMontantMin()) < 0) {
            erreurs.add(new ErreurChamp("montant", String.format(
                    "Le montant minimum est de %s FCFA",
                    formaterMontant(config.getMontantMin()))));
        }
        if (request.montant().compareTo(config.getMontantMax()) > 0) {
            erreurs.add(new ErreurChamp("montant", String.format(
                    "Le montant maximum est de %s FCFA",
                    formaterMontant(config.getMontantMax()))));
        }

        // Validation de la durée
        if (request.dureeMois() < config.getDureeMinMois()) {
            erreurs.add(new ErreurChamp("duree_mois", String.format(
                    "La durée minimale est de %d mois",
                    config.getDureeMinMois())));
        }
        if (request.dureeMois() > config.getDureeMaxMois()) {
            erreurs.add(new ErreurChamp("duree_mois", String.format(
                    "La durée maximale est de %d mois",
                    config.getDureeMaxMois())));
        }

        // Validation du taux
        if (request.taux().compareTo(config.getTauxNominalMin()) < 0) {
            erreurs.add(new ErreurChamp("taux", String.format(
                    "Le taux minimum est de %s%%",
                    config.getTauxNominalMin())));
        }
        if (request.taux().compareTo(config.getTauxNominalMax()) > 0) {
            erreurs.add(new ErreurChamp("taux", String.format(
                    "Le taux maximum est de %s%%",
                    config.getTauxNominalMax())));
        }

        // Validation taux d'usure BCEAO
        // taux_effectif = taux_saisi + coefficient_taxe
        BigDecimal tauxEffectif = request.taux().add(config.getCoefficientTaxe());
        if (tauxEffectif.compareTo(config.getTauxUsureApplique()) > 0) {
            erreurs.add(new ErreurChamp("taux", String.format(
                    "Le taux effectif de %s%% dépasse le taux d'usure légal de %s%%",
                    tauxEffectif, config.getTauxUsureApplique())));
        }

        if (!erreurs.isEmpty()) {
            throw new ValidationMetierException(erreurs);
        }
    }

    /**
     * Formate un montant FCFA avec séparateur de milliers pour les messages d'erreur.
     * Ex: 50000000 → "50 000 000"
     */
    private String formaterMontant(BigDecimal montant) {
        return String.format("%,.0f", montant).replace(",", " ");
    }
}
