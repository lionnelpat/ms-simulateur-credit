package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.config.SimulateurProperties.ProduitConfig;
import bank.cbao.ms_simulateur_credit.domain.entity.SimSimulation;
import bank.cbao.ms_simulateur_credit.dto.request.PartagerSimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.request.ProspectRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.request.SoumissionRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.response.PartagerSimulationResponseDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SoumissionResponseDTO;
import bank.cbao.ms_simulateur_credit.exception.LimiteEnvoisAtteintException;
import bank.cbao.ms_simulateur_credit.exception.ParametrageIndisponibleException;
import bank.cbao.ms_simulateur_credit.exception.SimulationDejaPartageException;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires du service d'orchestration.
 * Toutes les dépendances sont mockées — on teste uniquement
 * la logique d'orchestration et les règles de validation métier.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SimulateurService — Tests unitaires")
class SimulateurServiceImplTest {

    @Mock private ParametrageService parametrageService;
    @Mock private CalculMoteurService calculMoteurService;
    @Mock private SimSimulationRepository simulationRepository;
    @Mock private SimulationMapper simulationMapper;
    @Mock private ProspectMapper prospectMapper;
    @Mock private PdfService pdfService;
    @Mock private AntiSpamService antiSpamService;
    @Mock private EmailService emailService;
    @Mock private EmailTemplateService emailTemplateService;

    @InjectMocks
    private SimulateurServiceImpl simulateurService;

    private ProduitConfig configSN;
    private SimulationRequestDTO requestValide;
    private SimulationResultDTO resultatMock;

    @BeforeEach
    void setUp() {
        configSN = buildConfig();
        requestValide = buildRequestValide();
        resultatMock = buildResultatMock();
    }

    // =========================================================
    // Tests calculer()
    // =========================================================

    @Nested
    @DisplayName("calculer()")
    class CalculerTests {

        @Test
        @DisplayName("Doit retourner un résultat quand les paramètres sont valides")
        void devraitCalculerAvecParametresValides() {
            // Given
            when(parametrageService.getParametresProduit("SN", "CRED_CONSO_SN"))
                    .thenReturn(configSN);
            when(calculMoteurService.calculerEcheance(any(), anyInt(), any(), any(), any()))
                    .thenReturn(resultatMock);

            SimSimulation simulationSaved = new SimSimulation();
            simulationSaved.setId(2001L);
            when(simulationMapper.toEntityAnonymeEcheance(any(), any(), any()))
                    .thenReturn(simulationSaved);
            when(simulationRepository.save(any())).thenReturn(simulationSaved);

            // When
            SimulationResultDTO result = simulateurService.calculerEcheance(requestValide);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.simulationId()).isEqualTo(2001L);
            assertThat(result.montantEcheance())
                    .isEqualByComparingTo("91245.67");
            verify(calculMoteurService, times(1))
                    .calculerEcheance(any(), anyInt(), any(), any(), any());
            verify(simulationRepository, times(1)).save(any());
        }

        @Test
        @DisplayName("Doit lever ParametrageIndisponibleException si produit introuvable")
        void devraitLeverExceptionSiProduitIntrouvable() {
            // Given
            when(parametrageService.getParametresProduit(any(), any()))
                    .thenThrow(new ParametrageIndisponibleException("SN", "CRED_INEXISTANT"));

            SimulationRequestDTO requestInconnue = SimulationRequestDTO.builder()
                    .codePays("SN").produitCode("CRED_INEXISTANT")
                    .montant(new BigDecimal("2000000")).dureeMois(24)
                    .taux(new BigDecimal("8.0")).salaire(new BigDecimal("350000"))
                    .build();

            // When & Then
            assertThatThrownBy(() -> simulateurService.calculerEcheance(requestInconnue))
                    .isInstanceOf(ParametrageIndisponibleException.class);

            verify(calculMoteurService, never())
                    .calculerEcheance(any(), anyInt(), any(), any(), any());
        }

        @Test
        @DisplayName("Doit lever ValidationMetierException si montant trop faible")
        void devraitLeverExceptionSiMontantTropFaible() {
            // Given
            when(parametrageService.getParametresProduit("SN", "CRED_CONSO_SN"))
                    .thenReturn(configSN);

            SimulationRequestDTO request = SimulationRequestDTO.builder()
                    .codePays("SN").produitCode("CRED_CONSO_SN")
                    .montant(new BigDecimal("50000"))
                    .dureeMois(24).taux(new BigDecimal("8.0"))
                    .salaire(new BigDecimal("350000"))
                    .build();

            // When & Then
            assertThatThrownBy(() -> simulateurService.calculerEcheance(request))
                    .isInstanceOf(ValidationMetierException.class)
                    .satisfies(ex -> {
                        ValidationMetierException vex = (ValidationMetierException) ex;
                        assertThat(vex.getErreurs()).hasSize(1);
                        assertThat(vex.getErreurs().get(0).champ()).isEqualTo("montant");
                    });
        }

        @Test
        @DisplayName("Doit lever ValidationMetierException si montant trop élevé")
        void devraitLeverExceptionSiMontantTropEleve() {
            // Given
            when(parametrageService.getParametresProduit("SN", "CRED_CONSO_SN"))
                    .thenReturn(configSN);

            SimulationRequestDTO request = SimulationRequestDTO.builder()
                    .codePays("SN").produitCode("CRED_CONSO_SN")
                    .montant(new BigDecimal("100000000"))
                    .dureeMois(24).taux(new BigDecimal("8.0"))
                    .salaire(new BigDecimal("350000"))
                    .build();

            // When & Then
            assertThatThrownBy(() -> simulateurService.calculerEcheance(request))
                    .isInstanceOf(ValidationMetierException.class)
                    .satisfies(ex -> {
                        ValidationMetierException vex = (ValidationMetierException) ex;
                        assertThat(vex.getErreurs().get(0).champ()).isEqualTo("montant");
                    });
        }

        @Test
        @DisplayName("Doit lever ValidationMetierException si durée hors bornes")
        void devraitLeverExceptionSiDureeHorsBornes() {
            // Given
            when(parametrageService.getParametresProduit("SN", "CRED_CONSO_SN"))
                    .thenReturn(configSN);

            SimulationRequestDTO request = SimulationRequestDTO.builder()
                    .codePays("SN").produitCode("CRED_CONSO_SN")
                    .montant(new BigDecimal("2000000"))
                    .dureeMois(120)
                    .taux(new BigDecimal("8.0"))
                    .salaire(new BigDecimal("350000"))
                    .build();

            // When & Then
            assertThatThrownBy(() -> simulateurService.calculerEcheance(request))
                    .isInstanceOf(ValidationMetierException.class)
                    .satisfies(ex -> {
                        ValidationMetierException vex = (ValidationMetierException) ex;
                        assertThat(vex.getErreurs().get(0).champ()).isEqualTo("duree_mois");
                    });
        }

        @Test
        @DisplayName("Doit collecter toutes les erreurs (fail-all) — montant ET durée invalides")
        void devraitCollecterToutesLesErreurs() {
            // Given
            when(parametrageService.getParametresProduit("SN", "CRED_CONSO_SN"))
                    .thenReturn(configSN);

            SimulationRequestDTO request = SimulationRequestDTO.builder()
                    .codePays("SN").produitCode("CRED_CONSO_SN")
                    .montant(new BigDecimal("10000"))
                    .dureeMois(120)
                    .taux(new BigDecimal("8.0"))
                    .salaire(new BigDecimal("350000"))
                    .build();

            // When & Then
            assertThatThrownBy(() -> simulateurService.calculerEcheance(request))
                    .isInstanceOf(ValidationMetierException.class)
                    .satisfies(ex -> {
                        ValidationMetierException vex = (ValidationMetierException) ex;
                        assertThat(vex.getErreurs()).hasSizeGreaterThanOrEqualTo(2);
                    });
        }
    }

    // =========================================================
    // Tests calculerCapaciteEmprunt()
    // =========================================================

    @Nested
    @DisplayName("calculerCapaciteEmprunt()")
    class CalculerCapaciteEmpruntTests {

        @Test
        @DisplayName("Doit retourner un résultat quand les paramètres sont valides")
        void devraitCalculerAvecMensualiteValide() {
            // Given
            when(parametrageService.getParametresProduit("SN", "CRED_CONSO_SN"))
                    .thenReturn(configSN);
            when(calculMoteurService.calculerCapaciteEmprunt(any(), anyInt(), any(), any(), any()))
                    .thenReturn(resultatMock);

            SimSimulation simulationSaved = new SimSimulation();
            simulationSaved.setId(3001L);
            when(simulationMapper.toEntityAnonymeCapacite(any(), any(), any()))
                    .thenReturn(simulationSaved);
            when(simulationRepository.save(any())).thenReturn(simulationSaved);

            SimulationRequestDTO request = buildRequestCapacite();

            // When
            SimulationResultDTO result = simulateurService.calculerCapaciteEmprunt(request);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.simulationId()).isEqualTo(3001L);
            assertThat(result.montantEcheance()).isEqualByComparingTo("91245.67");
            verify(calculMoteurService, times(1))
                    .calculerCapaciteEmprunt(any(), anyInt(), any(), any(), any());
            verify(simulationRepository, times(1)).save(any());
        }

        @Test
        @DisplayName("Doit déléguer la mensualité au moteur de calcul")
        void devraitPasserMensualiteAuMoteur() {
            // Given
            when(parametrageService.getParametresProduit("SN", "CRED_CONSO_SN"))
                    .thenReturn(configSN);
            when(calculMoteurService.calculerCapaciteEmprunt(any(), anyInt(), any(), any(), any()))
                    .thenReturn(resultatMock);

            SimSimulation simulationSaved = new SimSimulation();
            simulationSaved.setId(3002L);
            when(simulationMapper.toEntityAnonymeCapacite(any(), any(), any()))
                    .thenReturn(simulationSaved);
            when(simulationRepository.save(any())).thenReturn(simulationSaved);

            BigDecimal mensualiteAttendue = new BigDecimal("91246");
            SimulationRequestDTO request = SimulationRequestDTO.builder()
                    .codePays("SN").produitCode("CRED_CONSO_SN")
                    .mensualite(mensualiteAttendue)
                    .dureeMois(24).taux(new BigDecimal("8.0"))
                    .salaire(new BigDecimal("350000"))
                    .build();

            // When
            simulateurService.calculerCapaciteEmprunt(request);

            // Then — le moteur est appelé avec la bonne mensualité
            verify(calculMoteurService).calculerCapaciteEmprunt(
                    org.mockito.ArgumentMatchers.eq(mensualiteAttendue),
                    anyInt(), any(), any(), any());
        }

        @Test
        @DisplayName("Doit lever ParametrageIndisponibleException si produit introuvable")
        void devraitLeverExceptionSiProduitIntrouvable() {
            // Given
            when(parametrageService.getParametresProduit(any(), any()))
                    .thenThrow(new ParametrageIndisponibleException("SN", "CRED_INEXISTANT"));

            SimulationRequestDTO request = SimulationRequestDTO.builder()
                    .codePays("SN").produitCode("CRED_INEXISTANT")
                    .mensualite(new BigDecimal("91246")).dureeMois(24)
                    .taux(new BigDecimal("8.0")).salaire(new BigDecimal("350000"))
                    .build();

            // When & Then
            assertThatThrownBy(() -> simulateurService.calculerCapaciteEmprunt(request))
                    .isInstanceOf(ParametrageIndisponibleException.class);

            verify(calculMoteurService, never())
                    .calculerCapaciteEmprunt(any(), anyInt(), any(), any(), any());
        }

        @Test
        @DisplayName("Doit lever ValidationMetierException si durée hors bornes")
        void devraitLeverExceptionSiDureeHorsBornes() {
            // Given
            when(parametrageService.getParametresProduit("SN", "CRED_CONSO_SN"))
                    .thenReturn(configSN);

            SimulationRequestDTO request = SimulationRequestDTO.builder()
                    .codePays("SN").produitCode("CRED_CONSO_SN")
                    .mensualite(new BigDecimal("91246"))
                    .dureeMois(120).taux(new BigDecimal("8.0"))
                    .salaire(new BigDecimal("350000"))
                    .build();

            // When & Then
            assertThatThrownBy(() -> simulateurService.calculerCapaciteEmprunt(request))
                    .isInstanceOf(ValidationMetierException.class)
                    .satisfies(ex -> {
                        ValidationMetierException vex = (ValidationMetierException) ex;
                        assertThat(vex.getErreurs().get(0).champ()).isEqualTo("duree_mois");
                    });

            verify(calculMoteurService, never())
                    .calculerCapaciteEmprunt(any(), anyInt(), any(), any(), any());
        }

        @Test
        @DisplayName("Doit lever ValidationMetierException si taux dépasse le taux d'usure")
        void devraitLeverExceptionSiTauxUsure() {
            // Given
            when(parametrageService.getParametresProduit("SN", "CRED_CONSO_SN"))
                    .thenReturn(configSN);

            SimulationRequestDTO request = SimulationRequestDTO.builder()
                    .codePays("SN").produitCode("CRED_CONSO_SN")
                    .mensualite(new BigDecimal("91246"))
                    .dureeMois(24).taux(new BigDecimal("20.0"))
                    .salaire(new BigDecimal("350000"))
                    .build();

            // When & Then
            assertThatThrownBy(() -> simulateurService.calculerCapaciteEmprunt(request))
                    .isInstanceOf(ValidationMetierException.class)
                    .satisfies(ex -> {
                        ValidationMetierException vex = (ValidationMetierException) ex;
                        assertThat(vex.getErreurs().get(0).champ()).isEqualTo("taux");
                    });
        }

        @Test
        @DisplayName("Le moteur n'est jamais appelé si la validation métier échoue")
        void moteurNonAppeleSiValidationEchoue() {
            // Given — durée invalide (120 > 84 mois max)
            when(parametrageService.getParametresProduit("SN", "CRED_CONSO_SN"))
                    .thenReturn(configSN);

            SimulationRequestDTO request = SimulationRequestDTO.builder()
                    .codePays("SN").produitCode("CRED_CONSO_SN")
                    .mensualite(new BigDecimal("91246"))
                    .dureeMois(120).taux(new BigDecimal("8.0"))
                    .build();

            // When & Then
            assertThatThrownBy(() -> simulateurService.calculerCapaciteEmprunt(request))
                    .isInstanceOf(ValidationMetierException.class);

            verify(calculMoteurService, never())
                    .calculerCapaciteEmprunt(any(), anyInt(), any(), any(), any());
        }
    }

    // =========================================================
    // Tests soumettre()
    // =========================================================

    @Nested
    @DisplayName("soumettre()")
    class SoumettreTests {

        @Test
        @DisplayName("Doit persister simulation + prospect et retourner l'ID")
        void devraitPersisterEtRetournerId() {
            // Given
            when(parametrageService.getParametresProduit("SN", "CRED_CONSO_SN"))
                    .thenReturn(configSN);
            when(calculMoteurService.calculerEcheance(any(), anyInt(), any(), any(), any()))
                    .thenReturn(resultatMock);

            SimSimulation simulationSaved = new SimSimulation();
            simulationSaved.setId(1042L);
            when(simulationMapper.toEntity(any(), any(), any()))
                    .thenReturn(simulationSaved);
            when(prospectMapper.toEntity(any(), any())).thenReturn(null);
            when(simulationRepository.save(any())).thenReturn(simulationSaved);

            // When
            SoumissionResponseDTO response =
                    simulateurService.soumettre(buildSoumissionRequest());

            // Then
            assertThat(response.simulationId()).isEqualTo(1042L);
            assertThat(response.message()).isNotBlank();
            verify(simulationRepository, times(1)).save(any());
        }

        @Test
        @DisplayName("Doit rejeter la soumission si les paramètres de simulation sont invalides")
        void devraitRejeterSoumissionSiSimulationInvalide() {
            // Given
            when(parametrageService.getParametresProduit("SN", "CRED_CONSO_SN"))
                    .thenReturn(configSN);

            SoumissionRequestDTO soumission = SoumissionRequestDTO.builder()
                    .simulation(SimulationRequestDTO.builder()
                            .codePays("SN").produitCode("CRED_CONSO_SN")
                            .montant(new BigDecimal("10000"))
                            .dureeMois(24).taux(new BigDecimal("8.0"))
                            .salaire(new BigDecimal("350000"))
                            .build())
                    .prospect(buildProspect())
                    .build();

            // When & Then
            assertThatThrownBy(() -> simulateurService.soumettre(soumission))
                    .isInstanceOf(ValidationMetierException.class);

            verify(simulationRepository, never()).save(any());
        }
    }

    // =========================================================
    // Tests partager()
    // =========================================================

    @Nested
    @DisplayName("partager()")
    class PartagerTests {

        @Test
        @DisplayName("Doit construire l'email via EmailTemplateService et l'envoyer")
        void devraitDeleguerConstructionEmailEtEnvoyer() {
            // Given
            when(parametrageService.getParametresProduit("SN", "CRED_CONSO_SN"))
                    .thenReturn(configSN);
            when(calculMoteurService.calculerEcheance(any(), anyInt(), any(), any(), any()))
                    .thenReturn(resultatMock);
            when(emailTemplateService.construireEmailSimulation(
                            anyString(), anyString(), anyString(), any(), any()))
                    .thenReturn("<html>email simulé</html>");

            // When
            PartagerSimulationResponseDTO response =
                    simulateurService.partager(buildPartagerRequest());

            // Then
            assertThat(response).isNotNull();
            assertThat(response.emailDestinataire()).isEqualTo("m.diallo@email.com");
            assertThat(response.message()).contains("Mamadou");

            // EmailTemplateService doit avoir été appelé avec les bons arguments
            verify(emailTemplateService, times(1))
                    .construireEmailSimulation(
                            anyString(), anyString(), anyString(), any(), any());

            // EmailService doit avoir reçu le corps produit par le template
            verify(emailService, times(1)).envoyer(any());
        }

        @Test
        @DisplayName("EmailTemplateService est appelé avant EmailService")
        void emailTemplateAppeleAvantEnvoi() {
            // Given
            when(parametrageService.getParametresProduit("SN", "CRED_CONSO_SN"))
                    .thenReturn(configSN);
            when(calculMoteurService.calculerEcheance(any(), anyInt(), any(), any(), any()))
                    .thenReturn(resultatMock);
            when(emailTemplateService.construireEmailSimulation(
                            anyString(), anyString(), anyString(), any(), any()))
                    .thenReturn("<html>corps</html>");

            // When
            simulateurService.partager(buildPartagerRequest());

            // Then — ordre d'appel vérifié via InOrder
            org.mockito.InOrder inOrder =
                    org.mockito.Mockito.inOrder(emailTemplateService, emailService);
            inOrder.verify(emailTemplateService).construireEmailSimulation(
                            anyString(), anyString(), anyString(), any(), any());
            inOrder.verify(emailService).envoyer(any());
        }

        @Test
        @DisplayName("Doit lever LimiteEnvoisAtteintException si anti-spam bloque")
        void devraitLeverExceptionSiAntiSpamBloque() {
            // Given
            doThrow(new LimiteEnvoisAtteintException("m.diallo@email.com"))
                    .when(antiSpamService).verifierLimiteEnvoi("m.diallo@email.com");

            // When & Then
            assertThatThrownBy(() -> simulateurService.partager(buildPartagerRequest()))
                    .isInstanceOf(LimiteEnvoisAtteintException.class)
                    .hasMessageContaining("m.diallo@email.com");

            verify(emailTemplateService, never())
                    .construireEmailSimulation(any(), any(), any(), any(), any());
            verify(emailService, never()).envoyer(any());
            verify(calculMoteurService, never())
                    .calculerEcheance(any(), anyInt(), any(), any(), any());
        }

        @Test
        @DisplayName("Doit lever SimulationDejaPartageException si déduplication bloque")
        void devraitLeverExceptionSiDeduplicationBloque() {
            // Given
            doThrow(new SimulationDejaPartageException("m.diallo@email.com"))
                    .when(antiSpamService).verifierDeduplication(any(), any());

            // When & Then
            assertThatThrownBy(() -> simulateurService.partager(buildPartagerRequest()))
                    .isInstanceOf(SimulationDejaPartageException.class)
                    .hasMessageContaining("m.diallo@email.com");

            verify(emailTemplateService, never())
                    .construireEmailSimulation(any(), any(), any(), any(), any());
            verify(emailService, never()).envoyer(any());
        }

        @Test
        @DisplayName("Doit lever ValidationMetierException si simulation invalide")
        void devraitLeverExceptionSiSimulationInvalide() {
            // Given
            when(parametrageService.getParametresProduit("SN", "CRED_CONSO_SN"))
                    .thenReturn(configSN);

            PartagerSimulationRequestDTO request = PartagerSimulationRequestDTO.builder()
                    .prenom("Mamadou").nom("Diallo")
                    .email("m.diallo@email.com")
                    .cguAccepted(true)
                    .simulation(SimulationRequestDTO.builder()
                            .codePays("SN").produitCode("CRED_CONSO_SN")
                            .montant(new BigDecimal("5000"))
                            .dureeMois(24).taux(new BigDecimal("8.0"))
                            .salaire(new BigDecimal("350000"))
                            .build())
                    .build();

            // When & Then
            assertThatThrownBy(() -> simulateurService.partager(request))
                    .isInstanceOf(ValidationMetierException.class);

            verify(emailTemplateService, never())
                    .construireEmailSimulation(any(), any(), any(), any(), any());
            verify(emailService, never()).envoyer(any());
        }
    }

    // =========================================================
    // Builders utilitaires
    // =========================================================

    private ProduitConfig buildConfig() {
        ProduitConfig config = new ProduitConfig();
        config.setCodePays("SN");
        config.setProduitCode("CRED_CONSO_SN");
        config.setProduitNom("Crédit Consommation Sénégal");
        config.setMethodeCalcul("AMORTISSEMENT_CONSTANT");
        config.setMontantMin(new BigDecimal("100000"));
        config.setMontantMax(new BigDecimal("50000000"));
        config.setDureeMinMois(6);
        config.setDureeMaxMois(84);
        config.setTauxNominalMin(new BigDecimal("6.5"));
        config.setTauxNominalMax(new BigDecimal("10.0"));
        config.setCoefficientTaxe(new BigDecimal("1.17"));
        config.setTauxEndettementMax(new BigDecimal("33.0"));
        config.setTauxUsureApplique(new BigDecimal("15.0"));
        return config;
    }

    private SimulationRequestDTO buildRequestValide() {
        return SimulationRequestDTO.builder()
                .codePays("SN").produitCode("CRED_CONSO_SN")
                .montant(new BigDecimal("2000000")).dureeMois(24)
                .taux(new BigDecimal("8.0")).salaire(new BigDecimal("350000"))
                .build();
    }

    private SimulationRequestDTO buildRequestCapacite() {
        return SimulationRequestDTO.builder()
                .codePays("SN").produitCode("CRED_CONSO_SN")
                .mensualite(new BigDecimal("91246")).dureeMois(24)
                .taux(new BigDecimal("8.0")).salaire(new BigDecimal("350000"))
                .build();
    }

    private SimulationResultDTO buildResultatMock() {
        return SimulationResultDTO.builder()
                .montantEcheance(new BigDecimal("91245.67"))
                .montantTotalCredit(new BigDecimal("2189896.08"))
                .montantTotalInterets(new BigDecimal("189896.08"))
                .tauxEndettement(new BigDecimal("26.07"))
                .alerteEndettement(false)
                .tableauAmortissement(Collections.emptyList())
                .build();
    }

    private SoumissionRequestDTO buildSoumissionRequest() {
        return SoumissionRequestDTO.builder()
                .simulation(requestValide)
                .prospect(buildProspect())
                .build();
    }

    private PartagerSimulationRequestDTO buildPartagerRequest() {
        return PartagerSimulationRequestDTO.builder()
                .prenom("Mamadou").nom("Diallo")
                .email("m.diallo@email.com")
                .cguAccepted(true)
                .simulation(requestValide)
                .build();
    }

    private ProspectRequestDTO buildProspect() {
        return ProspectRequestDTO.builder()
                .nom("Diallo").prenom("Mamadou")
                .telephone("+221771234567")
                .email("m.diallo@email.com")
                .zoneCode("SN_DAKAR_PLATEAU")
                .build();
    }
}