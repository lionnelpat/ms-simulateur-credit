package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.exception.LimiteEnvoisAtteintException;
import bank.cbao.ms_simulateur_credit.exception.SimulationDejaPartageException;
import bank.cbao.ms_simulateur_credit.service.AntiSpamService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * Protection anti-spam basée sur Redis — stratégie fail-open.
 *
 * <p>Stratégie : compteur atomique par email avec TTL de 1 heure.
 * {@code INCR} est atomique côté Redis — pas de race condition possible.</p>
 *
 * <p>Fail-open : si Redis est indisponible (connexion refusée, timeout, etc.),
 * l'envoi est autorisé plutôt que bloqué — on préfère risquer un envoi de trop
 * plutôt que de bloquer un prospect légitime à cause d'une infrastructure down.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AntiSpamServiceImpl implements AntiSpamService {

    private static final String KEY_PREFIX = "sim:antispam:email:";
    private static final long TTL_SECONDES = 3600L;

    private static final String DEDUP_KEY_PREFIX = "sim:dedup:";
    private static final long DEDUP_TTL_SECONDES = 86400L;

    private final RedisTemplate<String, String> redisTemplate;

    @Value("${antispam.max-envois-par-heure:3}")
    private int maxEnvoisParHeure;

    @Override
    public void verifierLimiteEnvoi(String email) {
        String key = KEY_PREFIX + email.toLowerCase();

        try {
            Long count = redisTemplate.opsForValue().increment(key);

            if (count == null) {
                log.warn("Redis a retourné null pour la clé {} — anti-spam ignoré (fail-open)", key);
                return;
            }

            if (count == 1L) {
                redisTemplate.expire(key, TTL_SECONDES, TimeUnit.SECONDS);
                log.debug("Anti-spam — premier envoi pour {} : TTL positionné à {}s", email, TTL_SECONDES);
            }

            if (count > maxEnvoisParHeure) {
                log.warn("Limite anti-spam atteinte — email={}, envois={}/{}", email, count, maxEnvoisParHeure);
                throw new LimiteEnvoisAtteintException(email);
            }

            log.debug("Anti-spam OK — email={}, envois={}/{}", email, count, maxEnvoisParHeure);

        } catch (LimiteEnvoisAtteintException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Service anti-spam indisponible (fail-open) — envoi autorisé pour {} : {}",
                    email, e.getMessage());
        }
    }

    @Override
    public void verifierDeduplication(String email, SimulationRequestDTO simulation) {
        String key = DEDUP_KEY_PREFIX
                + email.toLowerCase() + ":"
                + simulation.codePays().toUpperCase() + ":"
                + simulation.produitCode() + ":"
                + simulation.montant().toPlainString() + ":"
                + simulation.dureeMois() + ":"
                + simulation.taux().toPlainString();

        try {
            Boolean isNew = redisTemplate.opsForValue()
                    .setIfAbsent(key, "1", DEDUP_TTL_SECONDES, TimeUnit.SECONDS);

            if (Boolean.FALSE.equals(isNew)) {
                log.warn("Déduplication — simulation déjà partagée : email={}", email);
                throw new SimulationDejaPartageException(email);
            }

            if (isNew == null) {
                log.warn("Redis a retourné null pour la déduplication — ignoré (fail-open)");
            }

        } catch (SimulationDejaPartageException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Service de déduplication indisponible (fail-open) — envoi autorisé : {}",
                    e.getMessage());
        }
    }
}
