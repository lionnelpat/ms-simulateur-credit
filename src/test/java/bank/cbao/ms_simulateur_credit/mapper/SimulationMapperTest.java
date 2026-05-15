package bank.cbao.ms_simulateur_credit.mapper;

import bank.cbao.ms_simulateur_credit.config.SimulateurProperties.ProduitConfig;
import bank.cbao.ms_simulateur_credit.domain.entity.SimSimulation;
import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SimulationMapper — Tests unitaires")
class SimulationMapperTest {

    private SimulationMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new SimulationMapper();
    }

    @Nested
    @DisplayName("toEntity()")
    class ToEntityTests {

        @Test
        @DisplayName("Doit mapper tous les champs depuis request, result et config")
        void devraitMapperTousLesChamps() {
            // Given
            SimulationRequestDTO request = buildRequest("SN", new BigDecimal("2000000"), 24,
                    new BigDecimal("8.0"), new BigDecimal("350000"));
            SimulationResultDTO result = buildResult();
            ProduitConfig config = buildConfig();

            // When
            SimSimulation entity = mapper.toEntity(request, result, config);

            // Then — champs venant de request
            assertThat(entity.getMontant()).isEqualByComparingTo("2000000");
            assertThat(entity.getDureeMois()).isEqualTo(24);
            assertThat(entity.getTauxSaisi()).isEqualByComparingTo("8.0");
            assertThat(entity.getSalaire()).isEqualByComparingTo("350000");

            // champs venant de result
            assertThat(entity.getTauxEffectif()).isEqualByComparingTo("9.17");
            assertThat(entity.getMontantEcheance()).isEqualByComparingTo("91245.67");
            assertThat(entity.getMontantTotalCredit()).isEqualByComparingTo("2189896.08");
            assertThat(entity.getMontantTotalInterets()).isEqualByComparingTo("189896.08");
            assertThat(entity.getTauxEndettement()).isEqualByComparingTo("26.07");
            assertThat(entity.getAlerteEndettement()).isFalse();

            // champs venant de config
            assertThat(entity.getProduitCode()).isEqualTo("CRED_CONSO_SN");
            assertThat(entity.getProduitNom()).isEqualTo("Crédit Consommation Sénégal");
            assertThat(entity.getMethodeCalcul()).isEqualTo("AMORTISSEMENT_CONSTANT");
            assertThat(entity.getCoefficientTaxe()).isEqualByComparingTo("1.17");
        }

        @Test
        @DisplayName("Doit convertir codePays en majuscules")
        void devraitMettreCodePaysEnMajuscules() {
            // Given : codePays en minuscules
            SimulationRequestDTO request = buildRequest("sn", new BigDecimal("1000000"), 12,
                    new BigDecimal("7.0"), new BigDecimal("200000"));

            // When
            SimSimulation entity = mapper.toEntity(request, buildResult(), buildConfig());

            // Then
            assertThat(entity.getCodePays()).isEqualTo("SN");
        }

        @Test
        @DisplayName("Doit mapper les données de config correctement")
        void devraitMapperDonneesConfig() {
            // Given
            ProduitConfig config = buildConfig();
            config.setProduitCode("CRED_AUTO_BJ");
            config.setProduitNom("Crédit Auto Bénin");
            config.setMethodeCalcul("AMORTISSEMENT_CONSTANT");
            config.setCoefficientTaxe(new BigDecimal("1.18"));

            // When
            SimSimulation entity = mapper.toEntity(buildRequest("BJ", new BigDecimal("5000000"),
                    36, new BigDecimal("9.0"), new BigDecimal("700000")), buildResult(), config);

            // Then
            assertThat(entity.getProduitCode()).isEqualTo("CRED_AUTO_BJ");
            assertThat(entity.getProduitNom()).isEqualTo("Crédit Auto Bénin");
            assertThat(entity.getCoefficientTaxe()).isEqualByComparingTo("1.18");
        }
    }

    @Nested
    @DisplayName("arrondir() — méthode statique")
    class ArrondirTests {

        @Test
        @DisplayName("Doit avoir au maximum 2 décimales")
        void devraitAvoir2Decimales() {
            BigDecimal result = SimulationMapper.arrondir(new BigDecimal("1234.5678"));
            assertThat(result.scale()).isEqualTo(2);
        }

        @Test
        @DisplayName("Doit arrondir au centime supérieur (CEILING)")
        void devraitArrondirCeiling() {
            // 1234.001 → CEILING → 1234.01
            assertThat(SimulationMapper.arrondir(new BigDecimal("1234.001")))
                    .isEqualByComparingTo("1234.01");
        }

        @Test
        @DisplayName("Doit arrondir 1234.5678 à 1234.57 (CEILING)")
        void devraitArrondirValeurAvec4Decimales() {
            assertThat(SimulationMapper.arrondir(new BigDecimal("1234.5678")))
                    .isEqualByComparingTo("1234.57");
        }

        @Test
        @DisplayName("Ne doit pas modifier une valeur déjà à 2 décimales exactes")
        void devraitGarderValeurExacte() {
            assertThat(SimulationMapper.arrondir(new BigDecimal("1000.00")))
                    .isEqualByComparingTo("1000.00");
        }
    }

    // =========================================================
    // Builders utilitaires
    // =========================================================

    private SimulationRequestDTO buildRequest(String codePays, BigDecimal montant,
                                               int dureeMois, BigDecimal taux, BigDecimal salaire) {
        return SimulationRequestDTO.builder()
                .codePays(codePays)
                .produitCode("CRED_CONSO_SN")
                .montant(montant)
                .dureeMois(dureeMois)
                .taux(taux)
                .salaire(salaire)
                .build();
    }

    private SimulationResultDTO buildResult() {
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
}
