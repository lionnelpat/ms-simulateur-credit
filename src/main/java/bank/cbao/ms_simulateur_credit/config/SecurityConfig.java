package bank.cbao.ms_simulateur_credit.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Configuration Spring Security du microservice simulateur.
 *
 * <p>CORS : les origines autorisées sont lues depuis Consul KV ({@code cors.allowed-origins}).
 * Rechargeable à chaud sans redéploiement.</p>
 *
 * Itération 1 : endpoints de simulation publics (pas d'authentification).
 * Itération 2 : réactiver l'authentification JWT Keycloak (voir TODO ci-dessous).
 */
@Slf4j
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
@EnableConfigurationProperties(CorsProperties.class)
public class SecurityConfig {

    private final CorsProperties corsProperties;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // Pas de session — API REST stateless
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // CORS — origines configurées dans Consul KV
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                // Désactiver CSRF — inutile pour une API REST stateless
                .csrf(AbstractHttpConfigurer::disable)

                // Désactiver les headers de frame (non nécessaire mais propre)
                .headers(headers -> headers
                        .frameOptions(frameOptions -> frameOptions.disable()))

                // Désactiver le filtre Basic Auth par défaut
                .httpBasic(AbstractHttpConfigurer::disable)

                // Désactiver le formulaire de login par défaut
                .formLogin(AbstractHttpConfigurer::disable)

                .authorizeHttpRequests(auth -> auth
                        // ── Endpoints publics simulateur ──
                        .requestMatchers("/api/v1/simulations/**").permitAll()

                        // ── Endpoints back-office (TODO Itération 2 : sécuriser avec JWT Keycloak) ──
                        .requestMatchers("/api/v1/backoffice/**").permitAll()

                        // ── Actuator — public pour les healthchecks Docker ──
                        .requestMatchers("/actuator/**").permitAll()

                        // ── Tout le reste est bloqué par défaut ──
                        .anyRequest().authenticated()
                );

        /*
         * TODO Itération 2 — Réactiver l'authentification JWT Keycloak :
         *
         * .oauth2ResourceServer(oauth2 -> oauth2
         *     .jwt(jwt -> jwt
         *         .jwtAuthenticationConverter(jwtAuthenticationConverter())
         *     )
         * );
         */

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        List<String> origins = corsProperties.getAllowedOrigins();

        if (origins.isEmpty()) {
            log.warn("Aucune origine CORS configurée — toutes les origines cross-origin seront bloquées");
        } else {
            log.info("CORS — origines autorisées : {}", origins);
        }

        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "X-Requested-With"));
        config.setExposedHeaders(List.of("Content-Disposition"));
        config.setAllowCredentials(false);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
