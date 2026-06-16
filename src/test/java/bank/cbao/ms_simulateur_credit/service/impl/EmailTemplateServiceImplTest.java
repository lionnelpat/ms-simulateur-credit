package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitaires du service de rendu de templates email.
 *
 * <p>Stratégie : on appelle {@link EmailTemplateServiceImpl#chargerTemplate()}
 * manuellement via {@code @BeforeEach} pour simuler le {@code @PostConstruct}
 * sans démarrer le contexte Spring.</p>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("EmailTemplateService — Tests unitaires")
class EmailTemplateServiceImplTest {

    private EmailTemplateServiceImpl emailTemplateService;

    @BeforeEach
    void setUp() throws Exception {
        emailTemplateService = new EmailTemplateServiceImpl();
        emailTemplateService.chargerTemplate();
    }

    // =========================================================
    // Tests de substitution des variables
    // =========================================================

    @Nested
    @DisplayName("Substitution des variables")
    class SubstitutionTests {

        @Test
        @DisplayName("Doit injecter le prénom dans le corps du mail")
        void devraitInjecterPrenom() {
            String html = construire("Mamadou", "DIALLO");

            assertThat(html).contains("Mamadou");
            assertThat(html).doesNotContain("{{PRENOM}}");
        }

        @Test
        @DisplayName("Doit injecter le nom en majuscules")
        void devraitInjecterNomEnMajuscules() {
            String html = construire("Mamadou", "Diallo");

            // Le nom doit apparaître en majuscules (toUpperCase appliqué dans l'impl)
            assertThat(html).contains("DIALLO");
            assertThat(html).doesNotContain("{{NOM}}");
        }

        @Test
        @DisplayName("Doit injecter le nom du produit dans le sous-titre")
        void devraitInjecterProduitNom() {
            String html = construireAvecProduit("Mamadou", "DIALLO", "Crédit Consommation Sénégal");

            assertThat(html).contains("Crédit Consommation Sénégal");
            assertThat(html).doesNotContain("{{PRODUIT_NOM}}");
        }

        @Test
        @DisplayName("Doit injecter la date de simulation")
        void devraitInjecterDateSimulation() {
            String html = construire("Mamadou", "DIALLO");

            // La date est au format dd/MM/yyyy — on vérifie le pattern générique
            assertThat(html).doesNotContain("{{DATE_SIMULATION}}");
            // Au moins l'année courante est présente
            assertThat(html).containsPattern("\\d{2}/\\d{2}/\\d{4}");
        }

        @Test
        @DisplayName("Doit injecter la référence de simulation")
        void devraitInjecterRefSimulation() {
            String html = construire("Mamadou", "DIALLO");

            assertThat(html).doesNotContain("{{REF_SIMULATION}}");
            // Référence au format SIM-YYYYMMDD-NNN
            assertThat(html).containsPattern("SIM-\\d{8}-\\d{3}");
        }

        @Test
        @DisplayName("Doit injecter le montant formaté")
        void devraitInjecterMontantFormate() {
            String html = construire("Mamadou", "DIALLO");

            // 2 000 000 formaté avec séparateur de milliers
            assertThat(html).contains("2");
            assertThat(html).contains("000");
            assertThat(html).doesNotContain("{{MONTANT}}");
        }

        @Test
        @DisplayName("Doit injecter la durée en mois")
        void devraitInjecterDureeMois() {
            String html = construire("Mamadou", "DIALLO");

            assertThat(html).contains("24");
            assertThat(html).doesNotContain("{{DUREE_MOIS}}");
        }

        @Test
        @DisplayName("Doit injecter la mensualité")
        void devraitInjecterMontantEcheance() {
            String html = construire("Mamadou", "DIALLO");

            assertThat(html).contains("91").contains("246");
            assertThat(html).doesNotContain("{{MONTANT_ECHEANCE}}");
        }

        @Test
        @DisplayName("Doit injecter le montant total à rembourser")
        void devraitInjecterMontantTotalCredit() {
            String html = construire("Mamadou", "DIALLO");

            assertThat(html).contains("2").contains("189").contains("904");
            assertThat(html).doesNotContain("{{MONTANT_TOTAL_CREDIT}}");
        }

        @Test
        @DisplayName("Aucune variable {{...}} ne doit rester non substituée")
        void aucuneVariableNonSubstituee() {
            String html = construireAvecProduit("Fatou", "DIOP", "Crédit Immobilier BJ");

            assertThat(html).doesNotContainPattern("\\{\\{[A-Z_]+\\}\\}");
        }
    }

    // =========================================================
    // Tests sur l'alerte endettement
    // =========================================================

    @Nested
    @DisplayName("Alerte endettement")
    class AlerteEndettementTests {

        @Test
        @DisplayName("Aucune alerte si alerteEndettement = false")
        void pasDalerteHtmlSiNonAlerte() {
            String html = construire("Mamadou", "DIALLO");

            assertThat(html).doesNotContain("Taux d'endettement supérieur");
            assertThat(html).doesNotContain("FEF3CD");
        }

        @Test
        @DisplayName("Bloc alerte injecté si alerteEndettement = true")
        void alerteHtmlInjecteSiAlerte() {
            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", "DIALLO", "Crédit Conso SN",
                    buildRequest(), buildResultat(true));

            assertThat(html).contains("Taux d'endettement supérieur");
            assertThat(html).contains("33");
            assertThat(html).contains("FEF3CD");
        }

        @Test
        @DisplayName("Ligne taux endettement absente si taux null")
        void ligneTauxEndettementAbsenteSiNull() {
            SimulationResultDTO resultatSansTaux = SimulationResultDTO.builder()
                    .montantEcheance(new BigDecimal("91246"))
                    .montantTotalCredit(new BigDecimal("2189904"))
                    .montantTotalInterets(new BigDecimal("189904"))
                    .tauxEndettement(null)
                    .alerteEndettement(false)
                    .tableauAmortissement(Collections.emptyList())
                    .build();

            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", "DIALLO", "Crédit Conso SN", buildRequest(), resultatSansTaux);

            assertThat(html).doesNotContain("Taux d'endettement");
            assertThat(html).doesNotContain("{{TAUX_ENDETTEMENT_LIGNE}}");
        }

        @Test
        @DisplayName("Ligne taux endettement présente si taux non null")
        void ligneTauxEndettementPresenteSiNonNull() {
            SimulationResultDTO resultat = buildResultatAvecTauxEndettement(
                    new BigDecimal("26.07"), false);

            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", "DIALLO", "Crédit Conso SN", buildRequest(), resultat);

            assertThat(html).contains("Taux d'endettement");
            assertThat(html).contains("26,07");
        }
    }

    // =========================================================
    // Tests de robustesse
    // =========================================================

    @Nested
    @DisplayName("Robustesse")
    class RobustesseTests {

        @Test
        @DisplayName("Montant null retourne le tiret cadratin")
        void montantNullRetourneTiret() {
            SimulationResultDTO resultatNullMontant = SimulationResultDTO.builder()
                    .montantEcheance(null)
                    .montantTotalCredit(new BigDecimal("2189904"))
                    .montantTotalInterets(new BigDecimal("189904"))
                    .tauxEndettement(new BigDecimal("26.07"))
                    .alerteEndettement(false)
                    .tableauAmortissement(Collections.emptyList())
                    .build();

            // Ne doit pas lever NullPointerException
            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", "DIALLO", "Crédit Conso SN", buildRequest(), resultatNullMontant);

            assertThat(html).contains("—");
        }

        @Test
        @DisplayName("Nom null ne casse pas le rendu")
        void nomNullSupporté() {
            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", null, "Crédit Conso SN",
                    buildRequest(), buildResultat(false));

            assertThat(html).contains("Mamadou");
            assertThat(html).doesNotContain("{{NOM}}");
        }

        @Test
        @DisplayName("Caractères spéciaux dans le prénom ne cassent pas le rendu")
        void caracteresSpeciauxDansPrenomSupportes() {
            String html = emailTemplateService.construireEmailSimulation(
                    "Aïssatou", "DIOP", "Crédit Conso SN",
                    buildRequest(), buildResultat(false));

            assertThat(html).contains("Aïssatou");
        }

        @Test
        @DisplayName("Le HTML produit contient les balises structurelles de base")
        void htmlContientStructureDeBase() {
            String html = construire("Mamadou", "DIALLO");

            assertThat(html).contains("<html");
            assertThat(html).contains("<body");
            assertThat(html).contains("CBAO");
            assertThat(html).contains("ATTIJARIWAFA");
        }

        @Test
        @DisplayName("Le HTML contient la section Prochaines étapes")
        void htmlContientSectionProchainEtapes() {
            String html = construire("Mamadou", "DIALLO");

            assertThat(html).contains("Prochaines étapes");
            assertThat(html).contains("Créer mon compte en ligne");
        }

        @Test
        @DisplayName("Le HTML contient les 3 métriques principales")
        void htmlContientLesTroisMetriques() {
            String html = construire("Mamadou", "DIALLO");

            assertThat(html).containsIgnoringCase("durée du crédit");
            assertThat(html).containsIgnoringCase("mensualité");
            assertThat(html).containsIgnoringCase("montant demandé");
        }
    }

    // =========================================================
    // Builders utilitaires
    // =========================================================

    /** Appel standard avec prenom + nom + produit par défaut */
    private String construire(String prenom, String nom) {
        return emailTemplateService.construireEmailSimulation(
                prenom, nom, "Crédit Conso SN",
                buildRequest(), buildResultat(false));
    }

    /** Appel avec produit personnalisé */
    private String construireAvecProduit(String prenom, String nom, String produitNom) {
        return emailTemplateService.construireEmailSimulation(
                prenom, nom, produitNom,
                buildRequest(), buildResultat(false));
    }

    private SimulationRequestDTO buildRequest() {
        return SimulationRequestDTO.builder()
                .codePays("SN")
                .produitCode("CRED_CONSO_SN")
                .montant(new BigDecimal("2000000"))
                .dureeMois(24)
                .taux(new BigDecimal("8.0"))
                .salaire(new BigDecimal("350000"))
                .build();
    }

    private SimulationResultDTO buildResultat(boolean alerte) {
        return buildResultatAvecTauxEndettement(new BigDecimal("26.07"), alerte);
    }

    private SimulationResultDTO buildResultatAvecTauxEndettement(
            BigDecimal tauxEndettement, boolean alerte) {
        return SimulationResultDTO.builder()
                .montantEcheance(new BigDecimal("91246"))
                .montantTotalCredit(new BigDecimal("2189904"))
                .montantTotalInterets(new BigDecimal("189904"))
                .tauxEndettement(tauxEndettement)
                .alerteEndettement(alerte)
                .tableauAmortissement(Collections.emptyList())
                .build();
    }
}
