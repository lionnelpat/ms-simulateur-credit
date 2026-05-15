package bank.cbao.ms_simulateur_credit.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Configuration Spring Security du microservice simulateur.
 *
 * Itération 1 : les endpoints de simulation sont publics (pas d'authentification).
 * Le simulateur est accessible par tout prospect sans compte.
 *
 * Itération 2 : réactiver l'authentification JWT Keycloak en décommentant
 * le bloc oauth2ResourceServer et en supprimant le permitAll sur /api/v1/simulations/**.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // Pas de session — API REST stateless
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // Désactiver CSRF — inutile pour une API REST stateless
                // Sans ce disable, les POST retournent 403 même sans auth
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
}
