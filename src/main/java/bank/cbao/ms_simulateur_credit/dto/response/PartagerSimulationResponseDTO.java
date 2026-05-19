package bank.cbao.ms_simulateur_credit.dto.response;

import lombok.Builder;

@Builder
public record PartagerSimulationResponseDTO(
    String message,
    String emailDestinataire
) {}
