package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;
import bank.cbao.ms_simulateur_credit.service.EmailTemplateService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Implémentation du service de rendu de templates email.
 *
 * <p>Stratégie : le template HTML est chargé une seule fois au démarrage
 * ({@link PostConstruct}) et conservé en mémoire. Les variables
 * sont substituées via {@link String#replace} — pas de moteur
 * de template externe pour rester sans dépendance supplémentaire.</p>
 *
 * <p>Variables du template (syntaxe {{VARIABLE}}) :</p>
 * <ul>
 *   <li>{{PRENOM}}</li>
 *   <li>{{NOM}}</li>
 *   <li>{{DATE_SIMULATION}}</li>
 *   <li>{{REF_SIMULATION}}</li>
 *   <li>{{PRODUIT_NOM}}</li>
 *   <li>{{MONTANT}}</li>
 *   <li>{{DUREE_MOIS}}</li>
 *   <li>{{TAUX}}</li>
 *   <li>{{MONTANT_ECHEANCE}}</li>
 *   <li>{{MONTANT_TOTAL_CREDIT}}</li>
 *   <li>{{MONTANT_TOTAL_INTERETS}}</li>
 *   <li>{{TAUX_ENDETTEMENT_LIGNE}}</li>
 *   <li>{{ALERTE_ENDETTEMENT}}</li>
 * </ul>
 */
@Slf4j
@Service
public class EmailTemplateServiceImpl implements EmailTemplateService {

    private static final String TEMPLATE_PATH = "templates/email-simulation.html";
    private static final String SEUIL_ENDETTEMENT_LABEL = "33 %";
    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter REF_DATE_FMT =
            DateTimeFormatter.ofPattern("yyyyMMdd");

    private String templateCache;

    @PostConstruct
    void chargerTemplate() throws IOException {
        ClassPathResource resource = new ClassPathResource(TEMPLATE_PATH);
        templateCache = resource.getContentAsString(StandardCharsets.UTF_8);
        log.info("Template email chargé : {}", TEMPLATE_PATH);
    }

    @Override
    public String construireEmailSimulation(
            String prenom,
            String nom,
            String produitNom,
            SimulationRequestDTO request,
            SimulationResultDTO result) {

        LocalDate today = LocalDate.now();
        String dateSimulation = today.format(DATE_FMT);
        String refSimulation = "SIM-" + today.format(REF_DATE_FMT)
                + "-" + String.format("%03d", ThreadLocalRandom.current().nextInt(1, 1000));

        return templateCache
                .replace("{{PRENOM}}", prenom)
                .replace("{{NOM}}", nom != null ? nom.toUpperCase(Locale.FRENCH) : "")
                .replace("{{DATE_SIMULATION}}", dateSimulation)
                .replace("{{REF_SIMULATION}}", refSimulation)
                .replace("{{PRODUIT_NOM}}", produitNom)
                .replace("{{MONTANT}}", formaterMontant(request.montant()))
                .replace("{{DUREE_MOIS}}", String.valueOf(request.dureeMois()))
                .replace("{{TAUX}}", String.format(Locale.FRENCH, "%.2f", request.taux()))
                .replace("{{MONTANT_ECHEANCE}}", formaterMontant(result.montantEcheance()))
                .replace("{{MONTANT_TOTAL_CREDIT}}", formaterMontant(result.montantTotalCredit()))
                .replace("{{MONTANT_TOTAL_INTERETS}}", formaterMontant(result.montantTotalInterets()))
                .replace("{{TAUX_ENDETTEMENT_LIGNE}}", buildTauxEndettementLigne(result))
                .replace("{{ALERTE_ENDETTEMENT}}", buildAlerteEndettement(result));
    }

    // =========================================================
    // Builders de blocs HTML conditionnels
    // =========================================================

    /**
     * Carte affichant le taux d'endettement sous les 3 métriques.
     * Retourne une chaîne vide si le taux est absent.
     */
    private String buildTauxEndettementLigne(SimulationResultDTO result) {
        if (result.tauxEndettement() == null) {
            return "";
        }
        String taux = String.format(Locale.FRENCH, "%.2f", result.tauxEndettement());
        return "<table width='100%' cellpadding='0' cellspacing='0'"
                + " style='border:1px solid #E8E8E8;border-radius:4px;margin-bottom:10px;'>"
                + "<tr><td style='padding:12px 14px;'>"
                + "<table width='100%' cellpadding='0' cellspacing='0'><tr>"
                + "<td><p style='margin:0;font-size:9px;font-weight:bold;color:#999;"
                + "letter-spacing:0.6px;text-transform:uppercase;'>Taux d'endettement</p></td>"
                + "<td align='right'>"
                + "<span style='font-size:20px;font-weight:bold;color:#1E181A;'>" + taux + "</span>"
                + "<span style='font-size:12px;color:#555;'> %</span>"
                + "</td></tr></table>"
                + "</td></tr></table>";
    }

    /**
     * Bloc d'alerte affiché si le taux d'endettement dépasse le seuil BCEAO.
     * Retourne une chaîne vide si aucune alerte.
     */
    private String buildAlerteEndettement(SimulationResultDTO result) {
        if (!Boolean.TRUE.equals(result.alerteEndettement())) {
            return "";
        }
        return "<table width='100%' cellpadding='0' cellspacing='0'"
                + " style='background:#FEF3CD;border:1px solid #E75540;"
                + "border-radius:4px;margin-bottom:10px;'>"
                + "<tr><td style='padding:12px 16px;'>"
                + "<p style='margin:0;font-size:12px;color:#962814;line-height:1.5;'>"
                + "&#9888; Taux d'endettement supérieur au seuil BCEAO de "
                + SEUIL_ENDETTEMENT_LABEL + ". "
                + "Simulation présentée à titre indicatif.</p>"
                + "</td></tr></table>";
    }

    // =========================================================
    // Utilitaires de formatage
    // =========================================================

    /**
     * Formate un montant FCFA en entier avec séparateur de milliers (espace insécable).
     * Exemple : 2000000 → "2 000 000"
     */
    private String formaterMontant(BigDecimal montant) {
        if (montant == null) {
            return "—";
        }
        return String.format("%,.0f", montant).replace(",", " ");
    }
}
