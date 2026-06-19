package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.config.SimulateurProperties;
import bank.cbao.ms_simulateur_credit.config.SimulateurProperties.ProduitConfig;
import bank.cbao.ms_simulateur_credit.exception.ParametrageIndisponibleException;
import bank.cbao.ms_simulateur_credit.service.CatalogueService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ParametrageServiceImpl — Tests unitaires")
class ParametrageServiceImplTest {

    @Mock
    private CatalogueService catalogueService;

    @Mock
    private SimulateurProperties properties;

    @InjectMocks
    private ParametrageServiceImpl parametrageService;

    private ProduitConfig configSN;

    @BeforeEach
    void setUp() {
        configSN = new ProduitConfig();
        configSN.setCodePays("SN");
        configSN.setProduitCode("CRED_CONSO_SN");
        configSN.setProduitNom("Crédit Consommation Sénégal");
        configSN.setMontantMin(new BigDecimal("100000"));
        configSN.setMontantMax(new BigDecimal("50000000"));
        configSN.setDureeMinMois(6);
        configSN.setDureeMaxMois(84);
        configSN.setTauxNominalMin(new BigDecimal("6.5"));
        configSN.setTauxNominalMax(new BigDecimal("10.0"));
        configSN.setCoefficientTaxe(new BigDecimal("1.17"));
        configSN.setTauxEndettementMax(new BigDecimal("33.0"));
        configSN.setTauxUsureApplique(new BigDecimal("15.0"));
    }

    // =========================================================
    // Source principale : Redis (via CatalogueService)
    // =========================================================

    @Nested
    @DisplayName("Source Redis")
    class SourceRedisTests {

        @Test
        @DisplayName("Retourne la config depuis Redis quand disponible")
        void devraitRetournerConfigDepuisRedis() {
            when(catalogueService.getProduitConfig("SN", "CRED_CONSO_SN"))
                    .thenReturn(Optional.of(configSN));

            ProduitConfig result = parametrageService.getParametresProduit("SN", "CRED_CONSO_SN");

            assertThat(result).isNotNull();
            assertThat(result.getCodePays()).isEqualTo("SN");
            assertThat(result.getProduitCode()).isEqualTo("CRED_CONSO_SN");
            assertThat(result.getMontantMin()).isEqualByComparingTo("100000");
            verifyNoInteractions(properties);
        }
    }

    // =========================================================
    // Fallback : SimulateurProperties (Redis vide)
    // =========================================================

    @Nested
    @DisplayName("Fallback application.yaml")
    class FallbackYamlTests {

        @BeforeEach
        void redisVide() {
            when(catalogueService.getProduitConfig(anyString(), anyString()))
                    .thenReturn(Optional.empty());
        }

        @Test
        @DisplayName("Retourne la config depuis le YAML quand Redis est vide")
        void devraitRetournerConfigSiProduitTrouve() {
            when(properties.findProduit("SN", "CRED_CONSO_SN")).thenReturn(configSN);

            ProduitConfig result = parametrageService.getParametresProduit("SN", "CRED_CONSO_SN");

            assertThat(result).isNotNull();
            assertThat(result.getCodePays()).isEqualTo("SN");
            assertThat(result.getMontantMin()).isEqualByComparingTo("100000");
        }

        @Test
        @DisplayName("Lève ParametrageIndisponibleException si absent de Redis ET du YAML")
        void devraitLeverExceptionSiProduitIntrouvable() {
            when(properties.findProduit("SN", "PRODUIT_INEXISTANT")).thenReturn(null);

            assertThatThrownBy(() ->
                    parametrageService.getParametresProduit("SN", "PRODUIT_INEXISTANT"))
                    .isInstanceOf(ParametrageIndisponibleException.class);
        }

        @Test
        @DisplayName("Délègue à SimulateurProperties avec les bons arguments en fallback")
        void devraitPasserLesArgumentsCorrectement() {
            when(properties.findProduit("BJ", "CRED_CONSO_BJ")).thenReturn(configSN);

            parametrageService.getParametresProduit("BJ", "CRED_CONSO_BJ");

            verify(properties, times(1)).findProduit("BJ", "CRED_CONSO_BJ");
            verifyNoMoreInteractions(properties);
        }

        @Test
        @DisplayName("Le message de l'exception contient codePays et produitCode")
        void devraitLeverExceptionAvecCodesCorrects() {
            when(properties.findProduit("NE", "CRED_AUTO_NE")).thenReturn(null);

            assertThatThrownBy(() ->
                    parametrageService.getParametresProduit("NE", "CRED_AUTO_NE"))
                    .isInstanceOf(ParametrageIndisponibleException.class)
                    .hasMessageContaining("NE")
                    .hasMessageContaining("CRED_AUTO_NE");
        }
    }
}
