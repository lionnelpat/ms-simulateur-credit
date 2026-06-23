package bank.cbao.ms_simulateur_credit.dto.request;

import bank.cbao.ms_simulateur_credit.domain.enums.Periode;
import bank.cbao.ms_simulateur_credit.domain.enums.StatutSimulation;

import java.time.LocalDate;

public record FiltreSimulationDTO(
        String codePays,
        String produitCode,
        StatutSimulation statut,
        LocalDate dateDebut,
        LocalDate dateFin,
        Boolean alerteEndettement,
        String search,
        Periode periode,
        Boolean estLead
) {}
