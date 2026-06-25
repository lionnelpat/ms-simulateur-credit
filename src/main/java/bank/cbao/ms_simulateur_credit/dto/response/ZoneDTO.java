package bank.cbao.ms_simulateur_credit.dto.response;

import java.util.List;

public record ZoneDTO(
        String zone,
        int nbAgences,
        List<AgenceDTO> agences
) {
}
