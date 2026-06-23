package bank.cbao.ms_simulateur_credit.dto.response.backoffice;

import java.util.List;

public record VolumetrieHebdomadaireDTO(
        List<SemaineDTO> semaines
) {
    public record SemaineDTO(
            String label,
            long simulations,
            long leads
    ) {}
}
