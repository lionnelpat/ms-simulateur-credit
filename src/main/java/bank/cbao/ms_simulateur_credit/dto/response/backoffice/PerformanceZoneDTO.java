package bank.cbao.ms_simulateur_credit.dto.response.backoffice;

import java.math.BigDecimal;
import java.util.List;

public record PerformanceZoneDTO(
        List<ZoneDTO> zones
) {
    public record ZoneDTO(
            String zoneCode,
            String zoneLibelle,
            long leads,
            BigDecimal montantMoyen,
            double tauxConversionPct
    ) {}
}
