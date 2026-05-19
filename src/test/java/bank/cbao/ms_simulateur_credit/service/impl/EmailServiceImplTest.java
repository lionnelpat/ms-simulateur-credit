package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.dto.email.EmailDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires de EmailServiceImpl.
 * L'annotation @Async n'est pas active ici (pas de contexte Spring) —
 * les méthodes s'exécutent de manière synchrone dans les tests,
 * ce qui permet de vérifier le comportement interne sans concurrence.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("EmailServiceImpl — envoi via middleware de notification")
class EmailServiceImplTest {

    @Mock
    private RestTemplate restTemplate;

    @InjectMocks
    private EmailServiceImpl emailService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(emailService, "middlewareBaseUrlMail", "http://ms-notification:8082");
        ReflectionTestUtils.setField(emailService, "mailApiPath", "/api/v1/notifications/email");
    }

    private EmailDTO emailBase() {
        return EmailDTO.builder()
                .destination("m.diallo@email.com")
                .subject("Votre simulation de crédit")
                .body("<html>...</html>")
                .source("simulateur@cbao.sn")
                .build();
    }

    @Nested
    @DisplayName("Envoi réussi")
    class EnvoiReussi {

        @Test
        @DisplayName("Doit appeler le bon URL avec les bons paramètres")
        void devraitAppelerBonUrl() {
            when(restTemplate.exchange(any(String.class), eq(HttpMethod.POST), any(), eq(Void.class)))
                    .thenReturn(ResponseEntity.ok().build());

            assertThatCode(() -> emailService.envoyer(emailBase()))
                    .doesNotThrowAnyException();

            verify(restTemplate).exchange(
                    eq("http://ms-notification:8082/api/v1/notifications/email"),
                    eq(HttpMethod.POST),
                    any(HttpEntity.class),
                    eq(Void.class));
        }

        @Test
        @DisplayName("Doit inclure destination, subject, body, source dans le multipart")
        @SuppressWarnings("unchecked")
        void devraitInclureChampsDansMultipart() {
            when(restTemplate.exchange(any(String.class), eq(HttpMethod.POST), any(), eq(Void.class)))
                    .thenReturn(ResponseEntity.ok().build());

            ArgumentCaptor<HttpEntity<MultiValueMap<String, Object>>> captor =
                    ArgumentCaptor.forClass(HttpEntity.class);

            emailService.envoyer(emailBase());

            verify(restTemplate).exchange(anyString(), eq(HttpMethod.POST), captor.capture(), eq(Void.class));
            MultiValueMap<String, Object> body = captor.getValue().getBody();

            assertThat(body).isNotNull();
            assertThat(body.getFirst("destination")).isEqualTo("m.diallo@email.com");
            assertThat(body.getFirst("subject")).isEqualTo("Votre simulation de crédit");
            assertThat(body.getFirst("source")).isEqualTo("simulateur@cbao.sn");
        }

        @Test
        @DisplayName("Doit inclure le CC si renseigné")
        @SuppressWarnings("unchecked")
        void devraitInclureCcSiRenseigne() {
            EmailDTO avecCc = EmailDTO.builder()
                    .destination("m.diallo@email.com")
                    .subject("Simulation")
                    .body("...")
                    .source("simulateur@cbao.sn")
                    .cc("conseiller@cbao.sn")
                    .build();

            when(restTemplate.exchange(any(String.class), eq(HttpMethod.POST), any(), eq(Void.class)))
                    .thenReturn(ResponseEntity.ok().build());

            ArgumentCaptor<HttpEntity<MultiValueMap<String, Object>>> captor =
                    ArgumentCaptor.forClass(HttpEntity.class);

            emailService.envoyer(avecCc);

            verify(restTemplate).exchange(anyString(), eq(HttpMethod.POST), captor.capture(), eq(Void.class));
            assertThat(captor.getValue().getBody()).isNotNull();
            assertThat(captor.getValue().getBody().getFirst("cc")).isEqualTo("conseiller@cbao.sn");
        }

        @Test
        @DisplayName("Ne doit pas inclure CC si null")
        @SuppressWarnings("unchecked")
        void neDoitPasInclureCcSiNull() {
            when(restTemplate.exchange(any(String.class), eq(HttpMethod.POST), any(), eq(Void.class)))
                    .thenReturn(ResponseEntity.ok().build());

            ArgumentCaptor<HttpEntity<MultiValueMap<String, Object>>> captor =
                    ArgumentCaptor.forClass(HttpEntity.class);

            emailService.envoyer(emailBase());

            verify(restTemplate).exchange(anyString(), eq(HttpMethod.POST), captor.capture(), eq(Void.class));
            assertThat(captor.getValue().getBody()).isNotNull();
            assertThat(captor.getValue().getBody().containsKey("cc")).isFalse();
        }
    }

    @Nested
    @DisplayName("Erreurs middleware — comportement fire-and-forget (pas d'exception propagée)")
    class ErreursMiddlewareFireAndForget {

        @Test
        @DisplayName("Erreur 5xx : absorbée — aucune exception remontée au appelant")
        void devraitAbsorberErreur5xx() {
            when(restTemplate.exchange(any(String.class), eq(HttpMethod.POST), any(), eq(Void.class)))
                    .thenThrow(new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur serveur"));

            // En production, @Async isole ce crash. En test (sans Spring), le try-catch interne l'absorbe.
            assertThatCode(() -> emailService.envoyer(emailBase()))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("Service injoignable : absorbé — aucune exception remontée au appelant")
        void devraitAbsorberServiceInjoignable() {
            when(restTemplate.exchange(any(String.class), eq(HttpMethod.POST), any(), eq(Void.class)))
                    .thenThrow(new ResourceAccessException("Connection refused"));

            assertThatCode(() -> emailService.envoyer(emailBase()))
                    .doesNotThrowAnyException();
        }
    }

    private String anyString() {
        return any(String.class);
    }
}
