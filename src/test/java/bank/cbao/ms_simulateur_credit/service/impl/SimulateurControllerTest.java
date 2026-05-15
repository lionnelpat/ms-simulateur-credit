package bank.cbao.ms_simulateur_credit.service.impl;


import bank.cbao.ms_simulateur_credit.config.SecurityConfig;
import bank.cbao.ms_simulateur_credit.controller.SimulateurController;
import bank.cbao.ms_simulateur_credit.dto.request.ProspectRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.request.SoumissionRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SoumissionResponseDTO;
import bank.cbao.ms_simulateur_credit.exception.GlobalExceptionHandler;
import bank.cbao.ms_simulateur_credit.exception.ParametrageIndisponibleException;
import bank.cbao.ms_simulateur_credit.exception.ValidationMetierException;
import bank.cbao.ms_simulateur_credit.service.SimulateurService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests du controller via @WebMvcTest.
 * Contexte Web uniquement — SimulateurService est mocké.
 * On teste : routing, sérialisation JSON, codes HTTP, gestion des erreurs.
 */
@WebMvcTest(SimulateurController.class)
@Import({GlobalExceptionHandler.class, SecurityConfig.class})
@DisplayName("SimulateurController — Tests WebMvc")
class SimulateurControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private SimulateurService simulateurService;

    // =========================================================
    // POST /api/v1/simulations/calculer
    // =========================================================

    @Nested
    @DisplayName("POST /calculer")
    class CalculerTests {

        @Test
        @WithMockUser
        @DisplayName("HTTP 200 avec résultat valide")
        void devraitRetourner200AvecResultat() throws Exception {
            // Given
            when(simulateurService.calculer(any())).thenReturn(buildResultatMock());

            // When & Then
            mockMvc.perform(post("/api/v1/simulations/calculer")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(buildRequestValide())))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.montant_echeance").value(91245.67))
                    .andExpect(jsonPath("$.taux_effectif").value(9.17))
                    .andExpect(jsonPath("$.alerte_endettement").value(false))
                    .andExpect(jsonPath("$.tableau_amortissement").isArray());
        }

        @Test
        @WithMockUser
        @DisplayName("HTTP 422 si validation métier échoue")
        void devraitRetourner422SiValidationMetierEchoue() throws Exception {
            // Given
            when(simulateurService.calculer(any()))
                    .thenThrow(new ValidationMetierException(
                            "montant", "Le montant dépasse le plafond autorisé de 50 000 000 FCFA"));

            // When & Then
            mockMvc.perform(post("/api/v1/simulations/calculer")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(buildRequestValide())))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.errors[0].champ").value("montant"))
                    .andExpect(jsonPath("$.errors[0].message").isNotEmpty());
        }

        @Test
        @WithMockUser
        @DisplayName("HTTP 400 si payload incomplet (Bean Validation)")
        void devraitRetourner400SiPayloadIncomplet() throws Exception {
            // Given : payload sans montant
            String payloadIncomplet = """
                {
                    "code_pays": "SN",
                    "produit_code": "CRED_CONSO_SN",
                    "duree_mois": 24,
                    "taux": 8.0
                }
                """;

            // When & Then
            mockMvc.perform(post("/api/v1/simulations/calculer")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payloadIncomplet))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.errors").isArray());
        }

        @Test
        @WithMockUser
        @DisplayName("HTTP 503 si paramétrage indisponible")
        void devraitRetourner503SiParametrageIndisponible() throws Exception {
            // Given
            when(simulateurService.calculer(any()))
                    .thenThrow(new ParametrageIndisponibleException("SN", "CRED_CONSO_SN"));

            // When & Then
            mockMvc.perform(post("/api/v1/simulations/calculer")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(buildRequestValide())))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.code").value("PARAMETRAGE_INDISPONIBLE"));
        }
    }

    // =========================================================
    // POST /api/v1/simulations/soumettre
    // =========================================================

    @Nested
    @DisplayName("POST /soumettre")
    class SoumettreTests {

        @Test
        @WithMockUser
        @DisplayName("HTTP 201 avec ID de simulation")
        void devraitRetourner201AvecId() throws Exception {
            // Given
            when(simulateurService.soumettre(any()))
                    .thenReturn(SoumissionResponseDTO.builder()
                            .simulationId(1042L)
                            .message("Votre demande a bien été enregistrée. " +
                                    "Un conseiller vous contactera prochainement.")
                            .build());

            // When & Then
            mockMvc.perform(post("/api/v1/simulations/soumettre")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(buildSoumissionRequest())))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.simulation_id").value(1042))
                    .andExpect(jsonPath("$.message").isNotEmpty());
        }

        @Test
        @WithMockUser
        @DisplayName("HTTP 400 si données prospect manquantes")
        void devraitRetourner400SiProspectIncomplet() throws Exception {
            // Given : soumission sans email prospect
            String payload = """
                {
                    "simulation": {
                        "code_pays": "SN",
                        "produit_code": "CRED_CONSO_SN",
                        "montant": 2000000,
                        "duree_mois": 24,
                        "taux": 8.0,
                        "salaire": 350000
                    },
                    "prospect": {
                        "nom": "Diallo",
                        "prenom": "Mamadou",
                        "telephone": "+221771234567",
                        "zone_code": "SN_DAKAR_PLATEAU"
                    }
                }
                """;

            // When & Then
            mockMvc.perform(post("/api/v1/simulations/soumettre")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }

        @Test
        @WithMockUser
        @DisplayName("HTTP 422 si validation métier échoue à la soumission")
        void devraitRetourner422SiValidationEchoue() throws Exception {
            // Given
            when(simulateurService.soumettre(any()))
                    .thenThrow(new ValidationMetierException(
                            List.of(
                                    new bank.cbao.ms_simulateur_credit.dto.response
                                            .ValidationErrorResponseDTO.ErreurChamp(
                                            "montant", "Le montant minimum est de 100 000 FCFA"),
                                    new bank.cbao.ms_simulateur_credit.dto.response
                                            .ValidationErrorResponseDTO.ErreurChamp(
                                            "duree_mois", "La durée minimale est de 6 mois")
                            )));

            // When & Then
            mockMvc.perform(post("/api/v1/simulations/soumettre")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(buildSoumissionRequest())))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.errors").isArray())
                    .andExpect(jsonPath("$.errors.length()").value(2));
        }
    }

    // =========================================================
    // Builders utilitaires
    // =========================================================

    private SimulationRequestDTO buildRequestValide() {
        return SimulationRequestDTO.builder()
                .codePays("SN").produitCode("CRED_CONSO_SN")
                .montant(new BigDecimal("2000000")).dureeMois(24)
                .taux(new BigDecimal("8.0")).salaire(new BigDecimal("350000"))
                .build();
    }

    private SimulationResultDTO buildResultatMock() {
        return SimulationResultDTO.builder()
                .montantEcheance(new BigDecimal("91245.67"))
                .montantTotalCredit(new BigDecimal("2189896.08"))
                .montantTotalInterets(new BigDecimal("189896.08"))
                .tauxEffectif(new BigDecimal("9.17"))
                .tauxEndettement(new BigDecimal("26.07"))
                .alerteEndettement(false)
                .tableauAmortissement(Collections.emptyList())
                .build();
    }

    private SoumissionRequestDTO buildSoumissionRequest() {
        return SoumissionRequestDTO.builder()
                .simulation(buildRequestValide())
                .prospect(ProspectRequestDTO.builder()
                        .nom("Diallo").prenom("Mamadou")
                        .telephone("+221771234567")
                        .email("m.diallo@email.com")
                        .zoneCode("SN_DAKAR_PLATEAU")
                        .build())
                .build();
    }
}
