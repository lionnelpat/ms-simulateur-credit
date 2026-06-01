package bank.cbao.ms_simulateur_credit.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;

@Builder
public record PartagerSimulationResponseDTO(
        String message,
        @JsonProperty("email_destinataire")
        String emailDestinataire
) {}
