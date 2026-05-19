package bank.cbao.ms_simulateur_credit.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitaires de la configuration CORS.
 * Vérifie que les origines lues depuis CorsProperties sont correctement appliquées
 * dans la CorsConfigurationSource sans démarrer le contexte Spring complet.
 */
@DisplayName("CORS — Configuration")
class CorsConfigTest {

    private SecurityConfig securityConfig;

    @BeforeEach
    void setUp() {
        CorsProperties props = new CorsProperties();
        props.setAllowedOrigins(List.of("http://localhost:4200", "https://localhost:4200"));
        securityConfig = new SecurityConfig(props);
    }

    @Nested
    @DisplayName("corsConfigurationSource()")
    class CorsSourceTests {

        @Test
        @DisplayName("Doit autoriser les origines configurées")
        void devraitAutoriserOriginesConfigurees() {
            CorsConfigurationSource source = securityConfig.corsConfigurationSource();
            CorsConfiguration config = source.getCorsConfiguration(mockRequest("/api/v1/simulations/calculer"));

            assertThat(config).isNotNull();
            assertThat(config.getAllowedOrigins())
                    .containsExactlyInAnyOrder("http://localhost:4200", "https://localhost:4200");
        }

        @Test
        @DisplayName("Doit autoriser les méthodes HTTP nécessaires")
        void devraitAutoriserMethodesHttp() {
            CorsConfigurationSource source = securityConfig.corsConfigurationSource();
            CorsConfiguration config = source.getCorsConfiguration(mockRequest("/api/v1/simulations/calculer"));

            assertThat(config).isNotNull();
            assertThat(config.getAllowedMethods())
                    .containsExactlyInAnyOrder("GET", "POST", "PUT", "DELETE", "OPTIONS");
        }

        @Test
        @DisplayName("Doit autoriser les headers nécessaires")
        void devraitAutoriserHeaders() {
            CorsConfigurationSource source = securityConfig.corsConfigurationSource();
            CorsConfiguration config = source.getCorsConfiguration(mockRequest("/api/v1/simulations/calculer"));

            assertThat(config).isNotNull();
            assertThat(config.getAllowedHeaders())
                    .contains("Authorization", "Content-Type", "Accept");
        }

        @Test
        @DisplayName("Doit exposer Content-Disposition pour le téléchargement PDF")
        void devraitExposerContentDisposition() {
            CorsConfigurationSource source = securityConfig.corsConfigurationSource();
            CorsConfiguration config = source.getCorsConfiguration(mockRequest("/api/v1/simulations/pdf"));

            assertThat(config).isNotNull();
            assertThat(config.getExposedHeaders()).contains("Content-Disposition");
        }

        @Test
        @DisplayName("Ne doit pas appliquer CORS hors du préfixe /api/**")
        void neDoitPasAppliquerCorsSurActuator() {
            CorsConfigurationSource source = securityConfig.corsConfigurationSource();
            CorsConfiguration config = source.getCorsConfiguration(mockRequest("/actuator/health"));

            assertThat(config).isNull();
        }

        @Test
        @DisplayName("Doit retourner une liste vide si aucune origine configurée")
        void devraitGererOriginesVides() {
            CorsProperties emptyProps = new CorsProperties();
            SecurityConfig configSansOrigines = new SecurityConfig(emptyProps);

            CorsConfigurationSource source = configSansOrigines.corsConfigurationSource();
            CorsConfiguration config = source.getCorsConfiguration(mockRequest("/api/v1/simulations/calculer"));

            assertThat(config).isNotNull();
            assertThat(config.getAllowedOrigins()).isEmpty();
        }
    }

    private jakarta.servlet.http.HttpServletRequest mockRequest(String path) {
        org.springframework.mock.web.MockHttpServletRequest req =
                new org.springframework.mock.web.MockHttpServletRequest();
        req.setRequestURI(path);
        return req;
    }
}
