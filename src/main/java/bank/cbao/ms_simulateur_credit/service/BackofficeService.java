package bank.cbao.ms_simulateur_credit.service;

import bank.cbao.ms_simulateur_credit.domain.enums.Periode;
import bank.cbao.ms_simulateur_credit.dto.request.FiltreSimulationDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.DashboardStatsDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.PerformanceZoneDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.SimulationDetailDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.SimulationListItemDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.StatsSimulationDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.VolumetrieHebdomadaireDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface BackofficeService {

    /** Liste paginée de toutes les simulations (anonymes + leads) avec filtres dynamiques. */
    Page<SimulationListItemDTO> rechercherSimulations(FiltreSimulationDTO filtre, Pageable pageable);

    /** Liste paginée des leads uniquement (simulations avec prospect). */
    Page<SimulationListItemDTO> listerLeads(FiltreSimulationDTO filtre, Pageable pageable);

    /** Détail complet d'une simulation. */
    SimulationDetailDTO getSimulationDetail(Long id, String codePays);

    /** Statistiques agrégées par statut, produit, endettement. */
    StatsSimulationDTO getStats(String codePays);

    /** KPIs principaux du tableau de bord avec comparaison période précédente. */
    DashboardStatsDTO getDashboardStats(String codePays, Periode periode);

    /** Volumétrie hebdomadaire sur 8 semaines glissantes. */
    VolumetrieHebdomadaireDTO getVolumetrie(String codePays, Periode periode);

    /** Performance par zone géographique sur la période sélectionnée. */
    PerformanceZoneDTO getPerformanceZones(String codePays, Periode periode);
}
