package bank.cbao.ms_simulateur_credit.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestTemplate;

import java.util.concurrent.Executor;

/**
 * Configuration générale de l'application.
 * <p>
 * Active l'exécution asynchrone ({@code @Async}) pour l'envoi d'emails.
 * Le thread pool dédié ({@code emailTaskExecutor}) évite de bloquer les threads HTTP
 * si le middleware de notification est lent ou indisponible.
 * </p>
 */
@Slf4j
@Configuration
@EnableAsync
@EnableConfigurationProperties({SimulateurProperties.class, CorsProperties.class})
public class AppConfig implements AsyncConfigurer {

    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }

    /**
     * Thread pool dédié à l'envoi asynchrone des emails.
     * Limité à 5 threads max pour ne pas saturer le middleware de notification.
     */
    @Bean(name = "emailTaskExecutor")
    public Executor emailTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(5);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("email-async-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    /**
     * Gestionnaire d'exceptions pour les tâches asynchrones (@Async void).
     * Log les erreurs sans les perdre silencieusement.
     */
    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (ex, method, params) ->
                log.error("Erreur asynchrone dans {}.{}() : {}", method.getDeclaringClass().getSimpleName(),
                        method.getName(), ex.getMessage(), ex);
    }
}
