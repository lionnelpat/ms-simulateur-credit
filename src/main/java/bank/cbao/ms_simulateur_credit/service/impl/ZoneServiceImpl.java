package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.config.ZoneProperties;
import bank.cbao.ms_simulateur_credit.dto.external.ZonesResponseDTO;
import bank.cbao.ms_simulateur_credit.dto.response.ZoneDTO;
import bank.cbao.ms_simulateur_credit.service.ZoneService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;

/**
 * Implémentation du service zones/agences.
 *
 * <p>Clé Redis utilisée : {@code digicred:sim:zones:agences} — liste complète
 * {@link ZoneDTO} (avec agences imbriquées) en JSON.</p>
 *
 * <p>Lecture : Redis en priorité. Si le cache est vide (premier démarrage,
 * expiration ou flush manuel), un appel synchrone est fait vers ms-bo-credit
 * pour recharger et réindexer avant de répondre au frontend.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ZoneServiceImpl implements ZoneService {

    static final String KEY_ZONE_AGENCE = "digicred:sim:zones:agences";

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;
    private final RestTemplate catalogueRestTemplate;
    private final ZoneProperties properties;

    // =========================================================
    // Chargement depuis l'API externe
    // =========================================================

    @Override
    public void chargerZones() {
        log.info("Chargement des zones/agences depuis ms-bo-credit ({}{})",
                properties.getBaseUrl(), properties.getEndpoint());

        List<ZoneDTO> zones;
        try {
            String url = properties.getBaseUrl() + properties.getEndpoint();

            ResponseEntity<ZonesResponseDTO> response =
                    catalogueRestTemplate.getForEntity(url, ZonesResponseDTO.class);

            if (!response.getStatusCode().is2xxSuccessful()
                    || response.getBody() == null
                    || !response.getBody().isSuccess()
                    || response.getBody().getData() == null) {
                log.error("Réponse invalide du service zones — status={}", response.getStatusCode());
                return;
            }

            zones = response.getBody().getData();

        } catch (ResourceAccessException e) {
            log.error("Service zones inaccessible ({}) — le cache Redis existant est conservé",
                    properties.getBaseUrl());
            return;
        } catch (RestClientException e) {
            log.error("Erreur HTTP lors du chargement des zones", e);
            return;
        } catch (Exception e) {
            log.error("Erreur inattendue lors du chargement des zones", e);
            return;
        }

        indexerDansRedis(zones);
    }

    // =========================================================
    // Lecture depuis Redis
    // =========================================================

    @Override
    public List<ZoneDTO> getZoneWithAgences() {
        List<ZoneDTO> zones = lireDepuisRedis();
        if (!zones.isEmpty()) {
            return zones;
        }

        log.warn("Cache zones/agences vide — rechargement depuis ms-bo-credit");
        chargerZones();

        return lireDepuisRedis();
    }

    // =========================================================
    // Méthodes privées
    // =========================================================

    private List<ZoneDTO> lireDepuisRedis() {
        try {
            String json = redisTemplate.opsForValue().get(KEY_ZONE_AGENCE);
            if (json == null) return List.of();
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            log.error("Erreur lecture zone/agence Redis", e);
            return List.of();
        }
    }

    private void indexerDansRedis(List<ZoneDTO> zones) {
        try {
            redisTemplate.opsForValue().set(KEY_ZONE_AGENCE, objectMapper.writeValueAsString(zones));
            log.info("Zones/agences indexées — {} zone(s)", zones.size());
        } catch (Exception e) {
            log.error("Erreur sauvegarde zones/agences dans Redis", e);
        }
    }
}
