package bank.cbao.ms_simulateur_credit.dto.response.backoffice;

import java.math.BigDecimal;

public record DashboardStatsDTO(
        String codePays,
        String periode,
        long totalSimulations,
        long totalLeads,
        double tauxConversionPct,
        BigDecimal montantCumule,
        BigDecimal montantMoyen,
        long simulationsEnAttente,
        Double evolutionSimulationsPct
) {}
