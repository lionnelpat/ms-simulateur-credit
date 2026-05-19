package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.exception.LimiteEnvoisAtteintException;
import bank.cbao.ms_simulateur_credit.exception.SimulationDejaPartageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;

@ExtendWith(MockitoExtension.class)
@DisplayName("AntiSpamServiceImpl — protection anti-spam Redis")
class AntiSpamServiceImplTest {

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOps;

    @InjectMocks
    private AntiSpamServiceImpl antiSpamService;

    private static final String EMAIL = "test@exemple.com";
    private static final String KEY = "sim:antispam:email:test@exemple.com";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(antiSpamService, "maxEnvoisParHeure", 3);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
    }

    @Nested
    @DisplayName("Envois autorisés")
    class EnvoisAutorises {

        @Test
        @DisplayName("Premier envoi : passe et positionne le TTL")
        void devraitAutoriserPremierEnvoi() {
            when(valueOps.increment(KEY)).thenReturn(1L);

            assertThatCode(() -> antiSpamService.verifierLimiteEnvoi(EMAIL))
                    .doesNotThrowAnyException();

            verify(redisTemplate).expire(eq(KEY), eq(3600L), eq(TimeUnit.SECONDS));
        }

        @Test
        @DisplayName("Deuxième envoi : passe sans repositionner le TTL")
        void devraitAutoriserDeuxiemeEnvoi() {
            when(valueOps.increment(KEY)).thenReturn(2L);

            assertThatCode(() -> antiSpamService.verifierLimiteEnvoi(EMAIL))
                    .doesNotThrowAnyException();

            verify(redisTemplate, never()).expire(anyString(), anyLong(), any(TimeUnit.class));
        }

        @Test
        @DisplayName("Troisième envoi (limite exacte) : passe")
        void devraitAutoriserTroisiemeEnvoi() {
            when(valueOps.increment(KEY)).thenReturn(3L);

            assertThatCode(() -> antiSpamService.verifierLimiteEnvoi(EMAIL))
                    .doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("Envois rejetés")
    class EnvoisRejetes {

        @Test
        @DisplayName("Quatrième envoi : lève LimiteEnvoisAtteintException")
        void devraitRejeterQuatriemeEnvoi() {
            when(valueOps.increment(KEY)).thenReturn(4L);

            assertThatThrownBy(() -> antiSpamService.verifierLimiteEnvoi(EMAIL))
                    .isInstanceOf(LimiteEnvoisAtteintException.class)
                    .hasMessageContaining(EMAIL);
        }

        @Test
        @DisplayName("Email en majuscules : normalisé en minuscules pour la clé Redis")
        void devraitNormaliserEmailEnMinuscules() {
            String emailMajuscules = "TEST@EXEMPLE.COM";
            when(valueOps.increment(KEY)).thenReturn(1L);

            assertThatCode(() -> antiSpamService.verifierLimiteEnvoi(emailMajuscules))
                    .doesNotThrowAnyException();

            verify(valueOps).increment(KEY);
        }
    }

    @Nested
    @DisplayName("Redis indisponible (fail-open)")
    class RedisIndisponible {

        @Test
        @DisplayName("Redis retourne null : laisse passer sans exception")
        void devraitLaisserPasserSiRedisNull() {
            when(valueOps.increment(anyString())).thenReturn(null);

            assertThatCode(() -> antiSpamService.verifierLimiteEnvoi(EMAIL))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("Redis lève une exception (connexion refusée) : laisse passer sans exception")
        void devraitLaisserPasserSiRedisException() {
            when(valueOps.increment(anyString())).thenThrow(new RuntimeException("Connection refused to Redis"));

            // fail-open : l'exception Redis est absorbée, l'envoi email est autorisé
            assertThatCode(() -> antiSpamService.verifierLimiteEnvoi(EMAIL))
                    .doesNotThrowAnyException();
        }
    }

    // =========================================================
    // Tests verifierDeduplication()
    // =========================================================

    @Nested
    @DisplayName("Déduplication email+simulation")
    class DeduplicationTests {

        private static final String DEDUP_KEY =
                "sim:dedup:test@exemple.com:SN:CRED_CONSO_SN:2000000:24:8.0";

        private SimulationRequestDTO simulationRequest() {
            return SimulationRequestDTO.builder()
                    .codePays("SN")
                    .produitCode("CRED_CONSO_SN")
                    .montant(new BigDecimal("2000000"))
                    .dureeMois(24)
                    .taux(new BigDecimal("8.0"))
                    .build();
        }

        @Test
        @DisplayName("Première fois — setIfAbsent retourne true : autorisé")
        void devraitAutoriserPremierPartage() {
            when(valueOps.setIfAbsent(eq(DEDUP_KEY), eq("1"), anyLong(), any()))
                    .thenReturn(true);

            assertThatCode(() -> antiSpamService.verifierDeduplication(EMAIL, simulationRequest()))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("Simulation déjà partagée — setIfAbsent retourne false : lève SimulationDejaPartageException")
        void devraitRejeterSimulationDejaPartagee() {
            when(valueOps.setIfAbsent(eq(DEDUP_KEY), eq("1"), anyLong(), any()))
                    .thenReturn(false);

            assertThatThrownBy(() -> antiSpamService.verifierDeduplication(EMAIL, simulationRequest()))
                    .isInstanceOf(SimulationDejaPartageException.class)
                    .hasMessageContaining(EMAIL);
        }

        @Test
        @DisplayName("Email en majuscules : normalisé en minuscules pour la clé")
        void devraitNormaliserEmailEnMinuscules() {
            when(valueOps.setIfAbsent(eq(DEDUP_KEY), eq("1"), anyLong(), any()))
                    .thenReturn(true);

            assertThatCode(() -> antiSpamService.verifierDeduplication("TEST@EXEMPLE.COM", simulationRequest()))
                    .doesNotThrowAnyException();

            verify(valueOps).setIfAbsent(eq(DEDUP_KEY), eq("1"), anyLong(), any());
        }

        @Test
        @DisplayName("Redis retourne null (fail-open) : autorisé")
        void devraitAutoriserSiRedisNull() {
            when(valueOps.setIfAbsent(anyString(), anyString(), anyLong(), any()))
                    .thenReturn(null);

            assertThatCode(() -> antiSpamService.verifierDeduplication(EMAIL, simulationRequest()))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("Redis lève une exception (fail-open) : autorisé")
        void devraitAutoriserSiRedisException() {
            when(valueOps.setIfAbsent(anyString(), anyString(), anyLong(), any()))
                    .thenThrow(new RuntimeException("Connection refused"));

            assertThatCode(() -> antiSpamService.verifierDeduplication(EMAIL, simulationRequest()))
                    .doesNotThrowAnyException();
        }
    }
}
