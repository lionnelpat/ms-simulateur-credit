package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.dto.email.EmailDTO;
import bank.cbao.ms_simulateur_credit.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

/**
 * Envoi asynchrone d'email via le middleware de notification CBAO.
 *
 * <p>La méthode {@code envoyer()} s'exécute dans le thread pool {@code emailTaskExecutor}
 * (voir AppConfig). Le thread HTTP répond immédiatement au prospect sans attendre
 * la disponibilité du middleware. Les erreurs sont loguées — elles n'atteignent
 * jamais le prospect.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailServiceImpl implements EmailService {

    @Value("${middleware.base-url-mail}")
    private String middlewareBaseUrlMail;

    @Value("${middleware.mail.api-path}")
    private String mailApiPath;

    private final RestTemplate restTemplate;

    /**
     * Envoie l'email de manière asynchrone (fire-and-forget).
     * La réponse HTTP est renvoyée au client avant même que l'email soit parti.
     * En cas d'échec, l'erreur est loguée et l'exécution asynchrone se termine proprement.
     */
    @Async("emailTaskExecutor")
    @Override
    public void envoyer(EmailDTO emailDTO) {
        String url = middlewareBaseUrlMail + mailApiPath;
        log.info("Envoi email asynchrone vers {} — sujet : {}", emailDTO.getDestination(), emailDTO.getSubject());

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);

            HttpEntity<MultiValueMap<String, Object>> request =
                    new HttpEntity<>(buildMultipart(emailDTO), headers);

            restTemplate.exchange(url, HttpMethod.POST, request, Void.class);
            log.info("Email envoyé avec succès à {}", emailDTO.getDestination());

        } catch (HttpClientErrorException e) {
            log.error("Erreur client middleware email — status={}, corps={}, destinataire={}",
                    e.getStatusCode(), e.getResponseBodyAsString(), emailDTO.getDestination());
        } catch (HttpServerErrorException e) {
            log.error("Erreur serveur middleware email — status={}, destinataire={}",
                    e.getStatusCode(), emailDTO.getDestination());
        } catch (ResourceAccessException e) {
            log.error("Service de notification injoignable — destinataire={}, raison={}",
                    emailDTO.getDestination(), e.getMessage());
        } catch (Exception e) {
            log.error("Erreur inattendue lors de l'envoi email vers {}", emailDTO.getDestination(), e);
        }
    }

    private MultiValueMap<String, Object> buildMultipart(EmailDTO emailDTO) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("destination", emailDTO.getDestination());
        body.add("subject", emailDTO.getSubject());
        body.add("body", emailDTO.getBody());
        body.add("source", emailDTO.getSource());
        if (emailDTO.getCc() != null && !emailDTO.getCc().isBlank()) {
            body.add("cc", emailDTO.getCc());
        }
        return body;
    }
}
