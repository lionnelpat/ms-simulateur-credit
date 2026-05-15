package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.response.LigneAmortissementDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PdfServiceImpl — génération du récapitulatif PDF")
class PdfServiceImplTest {

    private PdfServiceImpl pdfService;

    private static final String PRODUIT_NOM = "Crédit Consommation Sénégal";

    private SimulationRequestDTO requestBase;
    private SimulationResultDTO resultBase;

    @BeforeEach
    void setUp() {
        pdfService = new PdfServiceImpl();

        requestBase = SimulationRequestDTO.builder()
                .codePays("SN")
                .produitCode("CRED_CONSO_SN")
                .montant(new BigDecimal("2000000"))
                .dureeMois(24)
                .taux(new BigDecimal("8.0"))
                .salaire(new BigDecimal("500000"))
                .build();

        resultBase = SimulationResultDTO.builder()
                .montantEcheance(new BigDecimal("91503"))
                .montantTotalCredit(new BigDecimal("2196072"))
                .montantTotalInterets(new BigDecimal("196072"))
                .tauxEffectif(new BigDecimal("9.17"))
                .tauxEndettement(new BigDecimal("18.30"))
                .alerteEndettement(false)
                .tableauAmortissement(buildLignesAmortissement(24))
                .build();
    }

    @Nested
    @DisplayName("Validité du PDF généré")
    class ValiditePdf {

        @Test
        @DisplayName("devrait retourner un tableau de bytes non vide")
        void devraitRetournerBytesNonVides() {
            byte[] pdf = pdfService.genererRecapitulatifSimulation(requestBase, resultBase, PRODUIT_NOM);

            assertThat(pdf).isNotNull().isNotEmpty();
        }

        @Test
        @DisplayName("devrait générer un fichier PDF valide (magic bytes %PDF)")
        void devraitGenererPdfValide() {
            byte[] pdf = pdfService.genererRecapitulatifSimulation(requestBase, resultBase, PRODUIT_NOM);

            assertThat(pdf).hasSizeGreaterThan(100);
            assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
        }

        @Test
        @DisplayName("devrait générer un PDF de taille raisonnable pour 24 lignes")
        void devraitGenererPdfDeTailleRaisonnable() {
            byte[] pdf = pdfService.genererRecapitulatifSimulation(requestBase, resultBase, PRODUIT_NOM);

            // Un PDF avec 24 lignes doit faire au moins 5 Ko
            assertThat(pdf.length).isGreaterThan(5_000);
        }
    }

    @Nested
    @DisplayName("Contenu selon les paramètres")
    class ContenuPdf {

        @Test
        @DisplayName("devrait générer un PDF sans erreur avec alerte endettement")
        void devraitGenererPdfAvecAlerteEndettement() {
            SimulationResultDTO resultAvecAlerte = SimulationResultDTO.builder()
                    .montantEcheance(new BigDecimal("91503"))
                    .montantTotalCredit(new BigDecimal("2196072"))
                    .montantTotalInterets(new BigDecimal("196072"))
                    .tauxEffectif(new BigDecimal("9.17"))
                    .tauxEndettement(new BigDecimal("45.75"))
                    .alerteEndettement(true)
                    .tableauAmortissement(buildLignesAmortissement(24))
                    .build();

            byte[] pdf = pdfService.genererRecapitulatifSimulation(requestBase, resultAvecAlerte, PRODUIT_NOM);

            assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
        }

        @Test
        @DisplayName("devrait générer un PDF pour une longue durée (84 lignes)")
        void devraitGenererPdfAvecLongueduree() {
            SimulationRequestDTO requestLong = SimulationRequestDTO.builder()
                    .codePays("BJ")
                    .produitCode("CRED_CONSO_BJ")
                    .montant(new BigDecimal("5000000"))
                    .dureeMois(84)
                    .taux(new BigDecimal("8.5"))
                    .salaire(new BigDecimal("800000"))
                    .build();
            SimulationResultDTO resultLong = SimulationResultDTO.builder()
                    .montantEcheance(new BigDecimal("75000"))
                    .montantTotalCredit(new BigDecimal("6300000"))
                    .montantTotalInterets(new BigDecimal("1300000"))
                    .tauxEffectif(new BigDecimal("9.68"))
                    .tauxEndettement(new BigDecimal("9.37"))
                    .alerteEndettement(false)
                    .tableauAmortissement(buildLignesAmortissement(84))
                    .build();

            byte[] pdf = pdfService.genererRecapitulatifSimulation(requestLong, resultLong, PRODUIT_NOM);

            assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
            // 84 lignes → plusieurs pages → PDF plus grand
            assertThat(pdf.length).isGreaterThan(10_000);
        }

        @Test
        @DisplayName("devrait générer un PDF sans alerte endettement sans erreur")
        void devraitGenererPdfSansAlerteEndettement() {
            byte[] pdf = pdfService.genererRecapitulatifSimulation(requestBase, resultBase, PRODUIT_NOM);

            assertThat(pdf).isNotNull();
            assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
        }

        @Test
        @DisplayName("devrait générer un PDF valide quand le salaire est absent")
        void devraitGenererPdfSansSalaire() {
            SimulationRequestDTO requestSansSalaire = SimulationRequestDTO.builder()
                    .codePays("SN")
                    .produitCode("CRED_CONSO_SN")
                    .montant(new BigDecimal("2000000"))
                    .dureeMois(24)
                    .taux(new BigDecimal("8.0"))
                    .build();

            SimulationResultDTO resultSansSalaire = SimulationResultDTO.builder()
                    .montantEcheance(new BigDecimal("91503"))
                    .montantTotalCredit(new BigDecimal("2196072"))
                    .montantTotalInterets(new BigDecimal("196072"))
                    .tauxEffectif(new BigDecimal("9.17"))
                    .tauxEndettement(null)
                    .alerteEndettement(null)
                    .tableauAmortissement(buildLignesAmortissement(24))
                    .build();

            byte[] pdf = pdfService.genererRecapitulatifSimulation(
                    requestSansSalaire, resultSansSalaire, PRODUIT_NOM);

            assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
        }
    }

    // ===== Factory =====

    private List<LigneAmortissementDTO> buildLignesAmortissement(int n) {
        BigDecimal capital = new BigDecimal("2000000");
        BigDecimal echeance = new BigDecimal("91503");
        BigDecimal[] capitalRestant = {capital};

        return java.util.stream.IntStream.rangeClosed(1, n)
                .mapToObj(i -> {
                    BigDecimal interets = capitalRestant[0].multiply(new BigDecimal("0.00764"))
                            .setScale(2, java.math.RoundingMode.HALF_UP);
                    BigDecimal amortissement = echeance.subtract(interets);
                    BigDecimal capitalFin = capitalRestant[0].subtract(amortissement);
                    if (capitalFin.compareTo(BigDecimal.ZERO) < 0) {
                        capitalFin = BigDecimal.ZERO;
                    }
                    LigneAmortissementDTO ligne = LigneAmortissementDTO.builder()
                            .ligne(i)
                            .capitalDebut(capitalRestant[0])
                            .interets(interets)
                            .amortissement(amortissement)
                            .echeance(echeance)
                            .capitalFin(capitalFin)
                            .build();
                    capitalRestant[0] = capitalFin;
                    return ligne;
                })
                .toList();
    }
}
