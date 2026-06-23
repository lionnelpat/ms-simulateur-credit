package bank.cbao.ms_simulateur_credit.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;

import java.math.BigDecimal;
import java.util.List;

/**
 * Résultat d'un calcul de simulation retourné au prospect.
 * {@code simulationId} est présent uniquement pour les appels publics
 * (calculerEcheance / calculerCapaciteEmprunt) afin de permettre au frontend
 * de référencer la simulation sauvegardée.
 */
@Builder
public record SimulationResultDTO(

        Long simulationId,

        BigDecimal montantEcheance,

        BigDecimal montantTotalCredit,

        BigDecimal montantTotalInterets,

        BigDecimal tauxEndettement,

        @JsonProperty("alerte_endettement")
        Boolean alerteEndettement,

        @JsonInclude(JsonInclude.Include.NON_NULL)
        List<LigneAmortissementDTO> tableauAmortissement

) {}
