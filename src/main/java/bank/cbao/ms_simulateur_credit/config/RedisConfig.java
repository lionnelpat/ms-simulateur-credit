package bank.cbao.ms_simulateur_credit.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Configuration du RedisTemplate.
 * <p>
 * Sérialisation clé/valeur en String pour que les clés Redis soient
 * lisibles dans Adminer/Redis CLI (ex: digicred:sim:params:produit:SN:CRED_CONSO_SN).
 * </p>
 * Itération 1 : Redis non utilisé activement (paramétrage depuis application.yml).
 * Itération 2 : ParametrageRedisService utilisera ce template pour lire les params produit.
 */
@Configuration
public class RedisConfig {

    @Bean
    public RedisTemplate<String, String> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, String> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        // Clés et valeurs sérialisées en String — lisibles nativement dans Redis CLI
        StringRedisSerializer serializer = new StringRedisSerializer();
        template.setKeySerializer(serializer);
        template.setValueSerializer(serializer);
        template.setHashKeySerializer(serializer);
        template.setHashValueSerializer(serializer);

        template.afterPropertiesSet();
        return template;
    }
}
