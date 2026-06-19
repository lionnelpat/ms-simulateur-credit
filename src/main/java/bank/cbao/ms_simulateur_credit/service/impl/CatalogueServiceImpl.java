package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.config.CatalogueProperties;
import bank.cbao.ms_simulateur_credit.config.SimulateurProperties.ProduitConfig;
import bank.cbao.ms_simulateur_credit.dto.external.TypeCreditExterneDTO;
import bank.cbao.ms_simulateur_credit.dto.external.TypesCreditResponseDTO;
import bank.cbao.ms_simulateur_credit.dto.response.ProduitCatalogueDTO;
import bank.cbao.ms_simulateur_credit.service.CatalogueService;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Implémentation du service catalogue.
 *
 * <p>Clés Redis utilisées :</p>
 * <ul>
 *   <li>{@code digicred:sim:params:{PAYS}:{CODE}} — {@link ProduitConfig} JSON par produit</li>
 *   <li>{@code digicred:sim:catalogue:produits}   — liste complète {@link ProduitCatalogueDTO} JSON</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CatalogueServiceImpl implements CatalogueService {

    static final String KEY_CATALOGUE        = "digicred:sim:catalogue:produits";
    static final String KEY_PARAMS_PREFIX    = "digicred:sim:params:";
    private static final int PAGE_SIZE       = 200;

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;
    private final RestTemplate catalogueRestTemplate;
    private final CatalogueProperties properties;

    // =========================================================
    // Chargement depuis l'API externe
    // =========================================================

    @Override
    public void chargerProduits() {
        log.info("Chargement du catalogue produits depuis ms-bo-credit ({}{})",
                properties.getBaseUrl(), properties.getEndpoint());

        List<TypeCreditExterneDTO> tous = new ArrayList<>();
        int page = 0;

        try {
            // Récupération paginée — s'arrête dès que last == true
            boolean dernierePage = false;
            while (!dernierePage) {
                String url = properties.getBaseUrl() + properties.getEndpoint()
                        + "?page=" + page + "&size=" + PAGE_SIZE;

                ResponseEntity<TypesCreditResponseDTO> response =
                        catalogueRestTemplate.getForEntity(url, TypesCreditResponseDTO.class);

                if (!response.getStatusCode().is2xxSuccessful()
                        || response.getBody() == null
                        || !response.getBody().isSuccess()
                        || response.getBody().getData() == null
                        || response.getBody().getData().getContent() == null) {
                    log.error("Réponse invalide du catalogue — page={}, status={}",
                            page, response.getStatusCode());
                    return;
                }

                TypesCreditResponseDTO.Data data = response.getBody().getData();
                tous.addAll(data.getContent());
                dernierePage = data.isLast();
                page++;
            }

        } catch (ResourceAccessException e) {
            log.error("Service catalogue inaccessible ({}) — le cache Redis existant est conservé",
                    properties.getBaseUrl());
            return;
        } catch (RestClientException e) {
            log.error("Erreur HTTP lors du chargement du catalogue", e);
            return;
        } catch (Exception e) {
            log.error("Erreur inattendue lors du chargement du catalogue", e);
            return;
        }

        indexerDansRedis(tous);
    }

    // =========================================================
    // Lecture depuis Redis
    // =========================================================

    @Override
    public List<ProduitCatalogueDTO> getProduits() {
        try {
            String json = redisTemplate.opsForValue().get(KEY_CATALOGUE);
            if (json == null) {
                log.warn("Catalogue absent de Redis — liste vide retournée");
                return List.of();
            }
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            log.error("Erreur lecture catalogue Redis", e);
            return List.of();
        }
    }

    @Override
    public Optional<ProduitConfig> getProduitConfig(String codePays, String produitCode) {
        String key = buildParamsKey(codePays, produitCode);
        try {
            String json = redisTemplate.opsForValue().get(key);
            if (json == null) return Optional.empty();
            return Optional.of(objectMapper.readValue(json, ProduitConfig.class));
        } catch (Exception e) {
            log.error("Erreur lecture config Redis — clé={}", key, e);
            return Optional.empty();
        }
    }

    // =========================================================
    // Méthodes privées
    // =========================================================

    private void indexerDansRedis(List<TypeCreditExterneDTO> tous) {
        List<ProduitCatalogueDTO> catalogue = new ArrayList<>();
        int indexes = 0;

        for (TypeCreditExterneDTO dto : tous) {
            if (!dto.isActif()) continue;

            try {
                // Index params internes (ParametrageService)
                ProduitConfig config = toProduitConfig(dto);
                String configJson = objectMapper.writeValueAsString(config);
                redisTemplate.opsForValue().set(
                        buildParamsKey(dto.getCodePays(), dto.getCode()), configJson);

                // Liste catalogue (frontend)
                catalogue.add(toCatalogueDTO(dto));
                indexes++;

            } catch (Exception e) {
                log.warn("Produit ignoré lors de l'indexation Redis — code={}", dto.getCode(), e);
            }
        }

        try {
            redisTemplate.opsForValue().set(
                    KEY_CATALOGUE, objectMapper.writeValueAsString(catalogue));
        } catch (Exception e) {
            log.error("Erreur sauvegarde liste catalogue dans Redis", e);
        }

        log.info("Catalogue indexé — {} produit(s) actif(s) sur {} reçus", indexes, tous.size());
    }

    private ProduitConfig toProduitConfig(TypeCreditExterneDTO dto) {
        CatalogueProperties.Defaults def = properties.getDefaults();
        ProduitConfig config = new ProduitConfig();
        config.setCodePays(dto.getCodePays().toUpperCase());
        config.setProduitCode(dto.getCode().toUpperCase());
        config.setProduitNom(dto.getLibelle());
        config.setMethodeCalcul(def.getMethodeCalcul());
        config.setMontantMin(dto.getMontantMin());
        config.setMontantMax(dto.getMontantMax());
        config.setDureeMinMois(dto.getDureeMinMois());
        config.setDureeMaxMois(dto.getDureeMaxMois());
        config.setTauxNominalMin(dto.getTauxNominalMin());
        config.setTauxNominalMax(dto.getTauxNominalMax());
        config.setTauxNominalDefaut(dto.getTauxNominalDefaut());
        config.setCoefficientTaxe(
                dto.getCoefficientTaxe() != null ? dto.getCoefficientTaxe() : def.getCoefficientTaxe());
        config.setTauxEndettementMax(def.getTauxEndettementMax());
        config.setTauxUsureApplique(def.getTauxUsureApplique());
        return config;
    }

    private ProduitCatalogueDTO toCatalogueDTO(TypeCreditExterneDTO dto) {
        return ProduitCatalogueDTO.builder()
                .code(dto.getCode())
                .codePays(dto.getCodePays())
                .libellePays(dto.getLibellePays())
                .libelle(dto.getLibelle())
                .montantMin(dto.getMontantMin())
                .montantMax(dto.getMontantMax())
                .dureeMinMois(dto.getDureeMinMois())
                .dureeMaxMois(dto.getDureeMaxMois())
                .tauxNominalMin(dto.getTauxNominalMin())
                .tauxNominalMax(dto.getTauxNominalMax())
                .tauxNominalDefaut(dto.getTauxNominalDefaut())
                .build();
    }

    private String buildParamsKey(String codePays, String produitCode) {
        return KEY_PARAMS_PREFIX + codePays.toUpperCase() + ":" + produitCode.toUpperCase();
    }
}
