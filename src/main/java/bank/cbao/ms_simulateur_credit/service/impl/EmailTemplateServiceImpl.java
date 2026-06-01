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
import java.util.Locale;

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
            String produitNom,
            SimulationRequestDTO request,
            SimulationResultDTO result) {

        return templateCache
                .replace("{{PRENOM}}", prenom)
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
     * Ligne du tableau affichant le taux d'endettement.
     * Retourne une chaîne vide si le taux est absent.
     */
    private String buildTauxEndettementLigne(SimulationResultDTO result) {
        if (result.tauxEndettement() == null) {
            return "";
        }
        return "<tr><td style='padding:6px 12px;color:#666;'>Taux d'endettement</td>"
                + "<td style='padding:6px 12px;font-weight:bold;'>"
                + String.format(Locale.FRENCH, "%.2f %%", result.tauxEndettement())
                + "</td></tr>";
    }

    /**
     * Bloc d'alerte affiché si le taux d'endettement dépasse le seuil BCEAO.
     * Retourne une chaîne vide si aucune alerte.
     */
    private String buildAlerteEndettement(SimulationResultDTO result) {
        if (!Boolean.TRUE.equals(result.alerteEndettement())) {
            return "";
        }
        return "<p style='background:#FEF3CD;border:1px solid #E75540;"
                + "padding:10px;border-radius:4px;color:#962814;font-size:13px;'>"
                + "⚠ Taux d'endettement supérieur au seuil BCEAO de "
                + SEUIL_ENDETTEMENT_LABEL + ". "
                + "Simulation présentée à titre indicatif.</p>";
    }

    // =========================================================
    // Utilitaires de formatage
    // =========================================================

    /**
     * Formate un montant FCFA en entier avec séparateur de milliers.
     * Exemple : 2000000 → "2 000 000"
     */
    private String formaterMontant(BigDecimal montant) {
        if (montant == null) {
            return "—";
        }
        return String.format("%,.0f", montant).replace(",", "\u00A0");
    }
}
