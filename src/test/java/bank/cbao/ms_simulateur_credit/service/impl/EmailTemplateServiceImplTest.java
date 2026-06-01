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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
        // Simule le @PostConstruct sans Spring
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
            // When
            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", "Crédit Conso SN",
                    buildRequest(), buildResultat(false));

            // Then
            assertThat(html).contains("Mamadou");
            assertThat(html).doesNotContain("{{PRENOM}}");
        }

        @Test
        @DisplayName("Doit injecter le nom du produit")
        void devraitInjecterProduitNom() {
            // When
            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", "Crédit Consommation Sénégal",
                    buildRequest(), buildResultat(false));

            // Then
            assertThat(html).contains("Crédit Consommation Sénégal");
            assertThat(html).doesNotContain("{{PRODUIT_NOM}}");
        }

        @Test
        @DisplayName("Doit injecter le montant formaté en FCFA")
        void devraitInjecterMontantFormate() {
            // When
            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", "Crédit Conso SN",
                    buildRequest(), buildResultat(false));

            // Then — 2 000 000 formaté avec séparateur de milliers
            assertThat(html).contains("2");
            assertThat(html).contains("000");
            assertThat(html).doesNotContain("{{MONTANT}}");
        }

        @Test
        @DisplayName("Doit injecter la durée en mois")
        void devraitInjecterDureeMois() {
            // When
            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", "Crédit Conso SN",
                    buildRequest(), buildResultat(false));

            // Then
            assertThat(html).contains("24");
            assertThat(html).doesNotContain("{{DUREE_MOIS}}");
        }

        @Test
        @DisplayName("Doit injecter le taux nominal")
        void devraitInjecterTaux() {
            // When
            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", "Crédit Conso SN",
                    buildRequest(), buildResultat(false));

            // Then
            assertThat(html).contains("8,00");
            assertThat(html).contains("8.00");
            assertThat(html).doesNotContain("{{TAUX}}");
        }

        @Test
        @DisplayName("Doit injecter la mensualité")
        void devraitInjecterMontantEcheance() {
            // When
            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", "Crédit Conso SN",
                    buildRequest(), buildResultat(false));

            // Then
            assertThat(html).contains("91").contains("246");
            assertThat(html).doesNotContain("{{MONTANT_ECHEANCE}}");
        }

        @Test
        @DisplayName("Aucune variable {{...}} ne doit rester non substituée")
        void aucuneVariableNonSubstituee() {
            // When
            String html = emailTemplateService.construireEmailSimulation(
                    "Fatou", "Crédit Immobilier BJ",
                    buildRequest(), buildResultat(false));

            // Then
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
            // When
            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", "Crédit Conso SN",
                    buildRequest(), buildResultat(false));

            // Then — le bloc alerte ne doit pas apparaître
            assertThat(html).doesNotContain("Taux d'endettement supérieur");
            assertThat(html).doesNotContain("FEF3CD");
        }

        @Test
        @DisplayName("Bloc alerte injecté si alerteEndettement = true")
        void alerteHtmlInjecteSiAlerte() {
            // When
            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", "Crédit Conso SN",
                    buildRequest(), buildResultat(true));

            // Then
            assertThat(html).contains("Taux d'endettement supérieur");
            assertThat(html).contains("33");
            assertThat(html).contains("FEF3CD");
        }

        @Test
        @DisplayName("Ligne taux endettement absente si taux null")
        void ligneTauxEndettementAbsenteSiNull() {
            // Given
            SimulationResultDTO resultatSansTaux = SimulationResultDTO.builder()
                    .montantEcheance(new BigDecimal("91246"))
                    .montantTotalCredit(new BigDecimal("2189904"))
                    .montantTotalInterets(new BigDecimal("189904"))
                    .tauxEndettement(null)
                    .alerteEndettement(false)
                    .tableauAmortissement(Collections.emptyList())
                    .build();

            // When
            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", "Crédit Conso SN", buildRequest(), resultatSansTaux);

            // Then
            assertThat(html).doesNotContain("Taux d'endettement");
            assertThat(html).doesNotContain("{{TAUX_ENDETTEMENT_LIGNE}}");
        }

        @Test
        @DisplayName("Ligne taux endettement présente si taux non null")
        void ligneTauxEndettementPresenteSiNonNull() {
            // Given
            SimulationResultDTO resultat = buildResultatAvecTauxEndettement(
                    new BigDecimal("26.07"), false);

            // When
            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", "Crédit Conso SN", buildRequest(), resultat);

            // Then
            assertThat(html).contains("Taux d'endettement");
            assertThat(html).contains("26,07");
            assertThat(html).contains("26.07");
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
            // Given
            SimulationResultDTO resultatNullMontant = SimulationResultDTO.builder()
                    .montantEcheance(null)
                    .montantTotalCredit(new BigDecimal("2189904"))
                    .montantTotalInterets(new BigDecimal("189904"))
                    .tauxEndettement(new BigDecimal("26.07"))
                    .alerteEndettement(false)
                    .tableauAmortissement(Collections.emptyList())
                    .build();

            // When — ne doit pas lever NullPointerException
            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", "Crédit Conso SN", buildRequest(), resultatNullMontant);

            // Then
            assertThat(html).contains("—");
        }

        @Test
        @DisplayName("Caractères spéciaux dans le prénom ne cassent pas le rendu")
        void caracteresSpeciauxDansPrenomSupportes() {
            // When
            String html = emailTemplateService.construireEmailSimulation(
                    "Aïssatou", "Crédit Conso SN",
                    buildRequest(), buildResultat(false));

            // Then
            assertThat(html).contains("Aïssatou");
        }

        @Test
        @DisplayName("Le HTML produit contient les balises structurelles de base")
        void htmlContientStructureDeBase() {
            // When
            String html = emailTemplateService.construireEmailSimulation(
                    "Mamadou", "Crédit Conso SN",
                    buildRequest(), buildResultat(false));

            // Then
            assertThat(html).contains("<html");
            assertThat(html).contains("<body");
            assertThat(html).contains("CBAO Groupe");
        }
    }

    // =========================================================
    // Builders utilitaires
    // =========================================================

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
