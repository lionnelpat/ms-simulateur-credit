package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.config.SimulateurProperties.ProduitConfig;
import bank.cbao.ms_simulateur_credit.domain.entity.SimProspect;
import bank.cbao.ms_simulateur_credit.domain.entity.SimSimulation;
import bank.cbao.ms_simulateur_credit.dto.email.EmailDTO;
import bank.cbao.ms_simulateur_credit.dto.request.PartagerSimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.request.SoumissionRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.response.PartagerSimulationResponseDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SoumissionResponseDTO;
import bank.cbao.ms_simulateur_credit.dto.response.ValidationErrorResponseDTO.ErreurChamp;
import bank.cbao.ms_simulateur_credit.exception.ValidationMetierException;
import bank.cbao.ms_simulateur_credit.mapper.ProspectMapper;
import bank.cbao.ms_simulateur_credit.mapper.SimulationMapper;
import bank.cbao.ms_simulateur_credit.repository.SimSimulationRepository;
import bank.cbao.ms_simulateur_credit.service.AntiSpamService;
import bank.cbao.ms_simulateur_credit.service.CalculMoteurService;
import bank.cbao.ms_simulateur_credit.service.EmailService;
import bank.cbao.ms_simulateur_credit.service.EmailTemplateService;
import bank.cbao.ms_simulateur_credit.service.ParametrageService;
import bank.cbao.ms_simulateur_credit.service.PdfService;
import bank.cbao.ms_simulateur_credit.service.SimulateurService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Implémentation du service principal de simulation.
 *
 * <p>Orchestre dans l'ordre :</p>
 * <ol>
 *   <li>Récupération du paramétrage produit</li>
 *   <li>Validation métier (bornes, taux d'usure)</li>
 *   <li>Calcul (délégué à {@link CalculMoteurService})</li>
 *   <li>Persistance si soumission (atomique via {@code @Transactional})</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SimulateurServiceImpl implements SimulateurService {

    private static final String SUJET_EMAIL = "Votre simulation de crédit — CBAO Groupe";
    private static final String SOURCE_EMAIL = "simulateur@cbao.sn";
    private static final String ERR_PERSISTANCE =
            "Impossible d'enregistrer votre simulation. Veuillez réessayer ultérieurement.";

    private final ParametrageService parametrageService;
    private final CalculMoteurService calculMoteurService;
    private final SimSimulationRepository simulationRepository;
    private final SimulationMapper simulationMapper;
    private final ProspectMapper prospectMapper;
    private final AntiSpamService antiSpamService;
    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;
    private final PdfService pdfService;

    // =========================================================
    // POST /api/v1/simulations/calculerEcheance
    // =========================================================

    @Override
    public SimulationResultDTO calculerEcheance(SimulationRequestDTO request) {
        log.info("Calcul simulation — pays={}, produit={}, montant={}, durée={} mois",
                request.codePays(), request.produitCode(),
                request.montant(), request.dureeMois());

        ProduitConfig config = parametrageService.getParametresProduit(
                request.codePays(), request.produitCode());

        validerParametresMetier(request, config);

        return calculMoteurService.calculerEcheance(
                request.montant(),
                request.dureeMois(),
                request.taux(),
                request.salaire(),
                config
        );
    }

    // =========================================================
    // POST /api/v1/simulations/calculerCapaciteEmprunt
    // =========================================================
    @Override
    public SimulationResultDTO calculerCapaciteEmprunt(SimulationRequestDTO request) {
        log.info("Calcul simulation capacite emprunt — pays={}, produit={}, mensualité={}, durée={} mois",
                request.codePays(), request.produitCode(),
                request.mensualite(), request.dureeMois());

        ProduitConfig config = parametrageService.getParametresProduit(
                request.codePays(), request.produitCode());

        validerParametresMetier(request, config);

        return calculMoteurService.calculerCapaciteEmprunt(
                request.mensualite(),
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

        SimulationResultDTO resultat = calculerEcheance(request.simulation());

        ProduitConfig config = parametrageService.getParametresProduit(
                request.simulation().codePays(),
                request.simulation().produitCode());

        SimSimulation simulation = simulationMapper.toEntity(
                request.simulation(), resultat, config);

        SimProspect prospect = prospectMapper.toEntity(request.prospect(), simulation);
        simulation.setProspect(prospect);

        SimSimulation saved = persister(simulation, request);

        log.info("Simulation persistée avec succès — id={}", saved.getId());

        return SoumissionResponseDTO.builder()
                .simulationId(saved.getId())
                .message("Votre demande a bien été enregistrée. "
                        + "Un conseiller vous contactera prochainement.")
                .build();
    }

    // =========================================================
    // POST /api/v1/simulations/pdf
    // =========================================================

    @Override
    public byte[] genererPdfSimulation(SimulationRequestDTO request) {
        log.info("Génération PDF — pays={}, produit={}",
                request.codePays(), request.produitCode());

        ProduitConfig config = parametrageService.getParametresProduit(
                request.codePays(), request.produitCode());

        validerParametresMetier(request, config);

        SimulationResultDTO result = calculMoteurService.calculerEcheance(
                request.montant(),
                request.dureeMois(),
                request.taux(),
                request.salaire(),
                config);

        return pdfService.genererRecapitulatifSimulation(
                request, result, config.getProduitNom());
    }

    // =========================================================
    // POST /api/v1/simulations/partager
    // =========================================================

    @Override
    public PartagerSimulationResponseDTO partager(PartagerSimulationRequestDTO request) {
        String email = request.email();
        String prenom = request.prenom();

        log.info("Partage simulation — destinataire={} ({} {})",
                email, prenom, request.nom());

        antiSpamService.verifierLimiteEnvoi(email);
        antiSpamService.verifierDeduplication(email, request.simulation());

        SimulationResultDTO resultat = calculerEcheance(request.simulation());

        ProduitConfig config = parametrageService.getParametresProduit(
                request.simulation().codePays(),
                request.simulation().produitCode());

        String corpsHtml = emailTemplateService.construireEmailSimulation(
                prenom,
                request.nom(),
                config.getProduitNom(),
                request.simulation(),
                resultat);

        emailService.envoyer(EmailDTO.builder()
                .destination(email)
                .subject(SUJET_EMAIL)
                .body(corpsHtml)
                .source(SOURCE_EMAIL)
                .build());

        log.info("Envoi email déclenché pour {} <{}> — traitement asynchrone", prenom, email);

        return PartagerSimulationResponseDTO.builder()
                .message("Bonjour " + prenom + ", votre simulation vous sera envoyée "
                        + "sous quelques instants à l'adresse " + email + ".")
                .emailDestinataire(email)
                .build();
    }

    // =========================================================
    // Méthodes privées
    // =========================================================

    /**
     * Persiste la simulation en base avec gestion explicite des erreurs BDD.
     */
    private SimSimulation persister(SimSimulation simulation, SoumissionRequestDTO request) {
        try {
            return simulationRepository.save(simulation);
        } catch (DataAccessException e) {
            log.error("Erreur BDD — pays={}, produit={}",
                    request.simulation().codePays(),
                    request.simulation().produitCode(), e);
            throw new RuntimeException(ERR_PERSISTANCE, e);
        }
    }

    /**
     * Valide les paramètres de simulation contre les bornes du produit.
     *
     * <p>Stratégie fail-all : toutes les erreurs sont collectées avant
     * de lever l'exception, afin de retourner un maximum d'informations
     * au prospect en un seul appel.</p>
     */
    private void validerParametresMetier(SimulationRequestDTO request, ProduitConfig config) {
        List<ErreurChamp> erreurs = new ArrayList<>();

        // verifie si montant est defini dans la request avant de faire les validations metier
        if (request.montant() != null) {
            validerMontant(request.montant(), config, erreurs);
        }
        // verifie si mensualite est defini dans la request avant de faire les validations metier
        if (request.mensualite() != null) {
            validerMensualie(request.mensualite(), erreurs);
        }

        validerDuree(request.dureeMois(), config, erreurs);
        validerTaux(request.taux(), config, erreurs);

        if (!erreurs.isEmpty()) {
            throw new ValidationMetierException(erreurs);
        }
    }

    private void validerMontant(
            BigDecimal montant, ProduitConfig config, List<ErreurChamp> erreurs) {

        if (montant.compareTo(config.getMontantMin()) < 0) {
            erreurs.add(new ErreurChamp("montant",
                    "Le montant minimum est de "
                            + formaterMontant(config.getMontantMin()) + " FCFA"));
        }
        if (montant.compareTo(config.getMontantMax()) > 0) {
            erreurs.add(new ErreurChamp("montant",
                    "Le montant maximum est de "
                            + formaterMontant(config.getMontantMax()) + " FCFA"));
        }
    }

    private void validerMensualie(BigDecimal mensualite, List<ErreurChamp> erreurs) {
        if (mensualite.compareTo(BigDecimal.ZERO) <= 0) {
            erreurs.add(new ErreurChamp("mensualite",
                    "La mensualité doit être supérieure à 0 FCFA"));
        }
    }

    private void validerDuree(
            int dureeMois, ProduitConfig config, List<ErreurChamp> erreurs) {

        if (dureeMois < config.getDureeMinMois()) {
            erreurs.add(new ErreurChamp("duree_mois",
                    "La durée minimale est de " + config.getDureeMinMois() + " mois"));
        }
        if (dureeMois > config.getDureeMaxMois()) {
            erreurs.add(new ErreurChamp("duree_mois",
                    "La durée maximale est de " + config.getDureeMaxMois() + " mois"));
        }
    }

    private void validerTaux(
            BigDecimal taux, ProduitConfig config, List<ErreurChamp> erreurs) {

        if (taux.compareTo(config.getTauxNominalMin()) < 0) {
            erreurs.add(new ErreurChamp("taux",
                    "Le taux minimum est de " + config.getTauxNominalMin() + "%"));
        }
        if (taux.compareTo(config.getTauxNominalMax()) > 0) {
            erreurs.add(new ErreurChamp("taux",
                    "Le taux maximum est de " + config.getTauxNominalMax() + "%"));
        }

        BigDecimal tauxEffectif = taux.add(config.getCoefficientTaxe());
        if (tauxEffectif.compareTo(config.getTauxUsureApplique()) > 0) {
            erreurs.add(new ErreurChamp("taux",
                    "Le taux effectif de " + tauxEffectif
                            + "% dépasse le taux d'usure légal de "
                            + config.getTauxUsureApplique() + "%"));
        }
    }

    /**
     * Formate un montant FCFA avec séparateur de milliers.
     * Exemple : 50000000 → "50 000 000"
     */
    private String formaterMontant(BigDecimal montant) {
        return String.format("%,.0f", montant).replace(",", "\u00A0");
    }
}
