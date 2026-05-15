package bank.cbao.ms_simulateur_credit.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

/**
 * Payload de la soumission : regroupe la simulation et les données prospect.
 * Les deux sous-objets sont validés en cascade via @Valid.
 */
@Builder
public record SoumissionRequestDTO(

        @NotNull(message = "Les données de simulation sont obligatoires")
        @Valid
        SimulationRequestDTO simulation,

        @NotNull(message = "Les données du prospect sont obligatoires")
        @Valid
        ProspectRequestDTO prospect

) {}
