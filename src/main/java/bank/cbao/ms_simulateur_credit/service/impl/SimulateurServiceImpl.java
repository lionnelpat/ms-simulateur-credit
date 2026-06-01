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
    private final AntiSpamService antiSpamService;
    private final EmailService emailService;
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

        // Persistance atomique — protégée contre les erreurs BDD
        SimSimulation saved;
        try {
            saved = simulationRepository.save(simulation);
        } catch (DataAccessException e) {
            log.error("Erreur BDD lors de la persistance de la simulation — pays={}, produit={}",
                    request.simulation().codePays(), request.simulation().produitCode(), e);
            throw new RuntimeException(
                    "Impossible d'enregistrer votre simulation. Veuillez réessayer ultérieurement.", e);
        }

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
    // POST /api/v1/simulations/partager
    // =========================================================

    @Override
    public PartagerSimulationResponseDTO partager(PartagerSimulationRequestDTO request) {
        String email = request.email();
        String prenom = request.prenom();
        String nom = request.nom();
        log.info("Partage simulation par email — destinataire={} ({} {})", email, prenom, nom);

        antiSpamService.verifierLimiteEnvoi(email);
        antiSpamService.verifierDeduplication(email, request.simulation());

        SimulationResultDTO resultat = calculer(request.simulation());
        ProduitConfig config = parametrageService.getParametresProduit(
                request.simulation().codePays(), request.simulation().produitCode());

        String corps = construireCorpsEmail(request.simulation(), resultat, config.getProduitNom(), prenom);

        EmailDTO emailDTO = EmailDTO.builder()
                .destination(email)
                .subject("Votre simulation de crédit — CBAO Groupe")
                .body(corps)
                .source("simulateur@cbao.sn")
                .build();

        // Envoi asynchrone — la réponse est renvoyée immédiatement
        emailService.envoyer(emailDTO);

        log.info("Envoi email déclenché pour {} {} <{}> — traitement asynchrone en cours", prenom, nom, email);
        return PartagerSimulationResponseDTO.builder()
                .message("Bonjour " + prenom + ", votre simulation vous sera envoyée sous quelques instants à l'adresse " + email + ".")
                .emailDestinataire(email)
                .build();
    }

    private String construireCorpsEmail(
            SimulationRequestDTO req, SimulationResultDTO res, String produitNom, String prenom) {

        String tauxEndettementLigne = res.tauxEndettement() != null
                ? "<tr><td style='padding:6px 12px;color:#666;'>Taux d'endettement</td>"
                + "<td style='padding:6px 12px;font-weight:bold;'>"
                + String.format("%.2f %%", res.tauxEndettement()) + "</td></tr>"
                : "";

        String alerteLigne = Boolean.TRUE.equals(res.alerteEndettement())
                ? "<p style='background:#FEF3CD;border:1px solid #E75540;padding:10px;"
                + "border-radius:4px;color:#962814;font-size:13px;'>"
                + "⚠ Taux d'endettement supérieur au seuil BCEAO de 33 %. "
                + "Simulation présentée à titre indicatif.</p>"
                : "";

        return "<!DOCTYPE html><html><body style='font-family:Arial,sans-serif;color:#333;"
                + "max-width:600px;margin:auto;'>"
                + "<div style='background:#E75540;padding:20px;text-align:center;'>"
                + "<h1 style='color:white;margin:0;font-size:20px;'>CBAO Groupe</h1>"
                + "<p style='color:#FFCAC0;margin:4px 0 0;font-size:13px;'>"
                + "Récapitulatif de votre simulation de crédit</p>"
                + "</div>"
                + "<div style='padding:16px 20px 0;'>"
                + "<p style='margin:0;font-size:15px;'>Bonjour <strong>" + prenom + "</strong>,</p>"
                + "<p style='margin:6px 0 0;font-size:13px;color:#555;'>Voici le récapitulatif de votre simulation de crédit.</p>"
                + "</div>"
                + "<div style='background:#F7B61A;padding:10px 20px;'>"
                + "<p style='margin:0;font-weight:bold;color:#1E181A;font-size:14px;'>"
                + produitNom + "</p>"
                + "</div>"
                + "<div style='padding:20px;'>"
                + "<h2 style='color:#E75540;font-size:16px;border-bottom:2px solid #F7B61A;"
                + "padding-bottom:6px;'>Paramètres de simulation</h2>"
                + "<table style='width:100%;border-collapse:collapse;'>"
                + "<tr style='background:#FFF5F5;'><td style='padding:6px 12px;color:#666;'>"
                + "Montant emprunté</td>"
                + "<td style='padding:6px 12px;font-weight:bold;'>"
                + formaterMontantEmail(req.montant()) + " FCFA</td></tr>"
                + "<tr><td style='padding:6px 12px;color:#666;'>Durée</td>"
                + "<td style='padding:6px 12px;font-weight:bold;'>"
                + req.dureeMois() + " mois</td></tr>"
                + "<tr style='background:#FFF5F5;'><td style='padding:6px 12px;color:#666;'>"
                + "Taux nominal (HT)</td>"
                + "<td style='padding:6px 12px;font-weight:bold;'>"
                + String.format("%.2f %%", req.taux()) + "</td></tr>"
                + "</table>"
                + "<h2 style='color:#E75540;font-size:16px;border-bottom:2px solid #F7B61A;"
                + "padding-bottom:6px;margin-top:24px;'>Résultats</h2>"
                + "<table style='width:100%;border-collapse:collapse;'>"
                + "<tr style='background:#E75540;'>"
                + "<td style='padding:8px 12px;color:white;font-weight:bold;'>Mensualité</td>"
                + "<td style='padding:8px 12px;color:white;font-weight:bold;font-size:18px;'>"
                + formaterMontantEmail(res.montantEcheance()) + " FCFA</td></tr>"
                + "<tr><td style='padding:6px 12px;color:#666;'>Total remboursé</td>"
                + "<td style='padding:6px 12px;font-weight:bold;'>"
                + formaterMontantEmail(res.montantTotalCredit()) + " FCFA</td></tr>"
                + "<tr style='background:#FFF5F5;'>"
                + "<td style='padding:6px 12px;color:#666;'>Coût total des intérêts</td>"
                + "<td style='padding:6px 12px;font-weight:bold;'>"
                + formaterMontantEmail(res.montantTotalInterets()) + " FCFA</td></tr>"
                + tauxEndettementLigne
                + "</table>"
                + alerteLigne
                + "<div style='background:#F9F9F9;border-left:4px solid #F7B61A;"
                + "padding:16px;margin-top:24px;border-radius:0 4px 4px 0;'>"
                + "<h3 style='color:#1E181A;margin:0 0 8px;font-size:14px;'>"
                + "Vous souhaitez aller plus loin ?</h3>"
                + "<p style='margin:0;font-size:13px;color:#555;'>Nos conseillers CBAO sont"
                + " disponibles pour étudier votre dossier et finaliser votre crédit.</p>"
                + "<p style='margin:8px 0 0;font-size:13px;'>"
                + "📞 <strong>+221 33 839 90 00</strong>"
                + " &nbsp;|&nbsp; ✉ <strong>contact@cbao.sn</strong>"
                + " &nbsp;|&nbsp; 🌐 <strong>www.cbao.sn</strong></p>"
                + "</div></div>"
                + "<div style='background:#1E181A;padding:12px 20px;text-align:center;"
                + "font-size:11px;color:#888;'>"
                + "Simulation à titre purement indicatif, sans valeur contractuelle. "
                + "CBAO Groupe — Tous droits réservés."
                + "</div></body></html>";
    }

    private String formaterMontantEmail(java.math.BigDecimal montant) {
        if (montant == null) {
            return "—";
        }
        return String.format("%,.0f", montant).replace(",", " ");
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
