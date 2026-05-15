package bank.cbao.ms_simulateur_credit.mapper;

import bank.cbao.ms_simulateur_credit.domain.entity.SimProspect;
import bank.cbao.ms_simulateur_credit.domain.entity.SimSimulation;
import bank.cbao.ms_simulateur_credit.dto.request.ProspectRequestDTO;
import org.springframework.stereotype.Component;

/**
 * Mapper manuel pour les prospects.
 */
@Component
public class ProspectMapper {

    /**
     * Construit l'entité SimProspect à partir du DTO et de la simulation persistée.
     *
     * @param dto        données saisies par le prospect dans le formulaire
     * @param simulation simulation à laquelle ce prospect est rattaché
     * @return entité prête à être persistée
     */
    public SimProspect toEntity(ProspectRequestDTO dto, SimSimulation simulation) {
        return SimProspect.builder()
                .simulation(simulation)
                .nom(dto.nom().trim())
                .prenom(dto.prenom().trim())
                .telephone(dto.telephone().trim())
                .email(dto.email().trim().toLowerCase())
                .zoneCode(dto.zoneCode().trim())
                // zone_libelle non renseigné en itération 1 (valeur opaque)
                // sera enrichi en itération 2 via l'API zones de ms-bo-credit
                .zoneLibelle(null)
                .build();
    }
}
