package bank.cbao.ms_simulateur_credit.controller;

import bank.cbao.ms_simulateur_credit.domain.enums.Periode;
import bank.cbao.ms_simulateur_credit.domain.enums.StatutSimulation;
import bank.cbao.ms_simulateur_credit.dto.request.FiltreSimulationDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.DashboardStatsDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.PerformanceZoneDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.SimulationDetailDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.SimulationListItemDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.StatsSimulationDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.VolumetrieHebdomadaireDTO;
import bank.cbao.ms_simulateur_credit.service.BackofficeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Endpoints back-office — réservés aux agents CBAO.
 *
 * Isolation multi-pays : {@code codePays} est optionnel (null = tous pays).
 * TODO Itération 2 : sécuriser avec JWT Keycloak et vérifier le claim pays du token.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/backoffice")
@RequiredArgsConstructor
public class BackofficeController {

    private final BackofficeService backofficeService;

    // ── Simulations ──────────────────────────────────────────────────────────

    /**
     * Liste paginée de toutes les simulations (anonymes + leads) avec filtres combinables.
     * Les simulations de plus de 90 jours sont automatiquement exclues.
     *
     * GET /api/v1/backoffice/simulations?codePays=SN&statut=SOUMISE&search=dupont&periode=TRENTE_JOURS
     */
    @GetMapping("/simulations")
    public ResponseEntity<Page<SimulationListItemDTO>> rechercherSimulations(
            @RequestParam(required = false)           String codePays,
            @RequestParam(required = false)           String produitCode,
            @RequestParam(required = false)           StatutSimulation statut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin,
            @RequestParam(required = false)           Boolean alerteEndettement,
            @RequestParam(required = false)           String search,
            @RequestParam(required = false)           Periode periode,
            @RequestParam(defaultValue = "0")         int page,
            @RequestParam(defaultValue = "20")        int size
    ) {
        FiltreSimulationDTO filtre = new FiltreSimulationDTO(
                codePays, produitCode, statut, dateDebut, dateFin,
                alerteEndettement, search, periode, null);
        Pageable pageable = PageRequest.of(page, size, Sort.by("dateSimulation").descending());
        return ResponseEntity.ok(backofficeService.rechercherSimulations(filtre, pageable));
    }

    /**
     * Liste paginée des leads uniquement (simulations ayant un prospect associé).
     *
     * GET /api/v1/backoffice/leads?codePays=SN&periode=SEPT_JOURS
     */
    @GetMapping("/leads")
    public ResponseEntity<Page<SimulationListItemDTO>> listerLeads(
            @RequestParam(required = false)           String codePays,
            @RequestParam(required = false)           String produitCode,
            @RequestParam(required = false)           StatutSimulation statut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin,
            @RequestParam(required = false)           Boolean alerteEndettement,
            @RequestParam(required = false)           String search,
            @RequestParam(required = false)           Periode periode,
            @RequestParam(defaultValue = "0")         int page,
            @RequestParam(defaultValue = "20")        int size
    ) {
        FiltreSimulationDTO filtre = new FiltreSimulationDTO(
                codePays, produitCode, statut, dateDebut, dateFin,
                alerteEndettement, search, periode, true);
        Pageable pageable = PageRequest.of(page, size, Sort.by("dateSimulation").descending());
        return ResponseEntity.ok(backofficeService.listerLeads(filtre, pageable));
    }

    /**
     * Statistiques agrégées par statut et produit (sans fenêtre temporelle).
     *
     * GET /api/v1/backoffice/simulations/stats?codePays=SN
     */
    @GetMapping("/simulations/stats")
    public ResponseEntity<StatsSimulationDTO> getStats(
            @RequestParam(required = false) String codePays
    ) {
        return ResponseEntity.ok(backofficeService.getStats(codePays));
    }

    /**
     * Détail complet d'une simulation avec données prospect.
     *
     * GET /api/v1/backoffice/simulations/42?codePays=SN
     */
    @GetMapping("/simulations/{id}")
    public ResponseEntity<SimulationDetailDTO> getDetail(
            @PathVariable Long id,
            @RequestParam(required = false) String codePays
    ) {
        return ResponseEntity.ok(backofficeService.getSimulationDetail(id, codePays));
    }

    // ── Dashboard ────────────────────────────────────────────────────────────

    /**
     * KPIs principaux du tableau de bord avec évolution vs période précédente.
     *
     * GET /api/v1/backoffice/dashboard/stats?codePays=SN&periode=TRENTE_JOURS
     */
    @GetMapping("/dashboard/stats")
    public ResponseEntity<DashboardStatsDTO> getDashboardStats(
            @RequestParam(required = false) String codePays,
            @RequestParam(required = false) Periode periode
    ) {
        return ResponseEntity.ok(backofficeService.getDashboardStats(codePays, periode));
    }

    /**
     * Volumétrie hebdomadaire sur 8 semaines glissantes.
     *
     * GET /api/v1/backoffice/dashboard/volumetrie?codePays=SN
     */
    @GetMapping("/dashboard/volumetrie")
    public ResponseEntity<VolumetrieHebdomadaireDTO> getVolumetrie(
            @RequestParam(required = false) String codePays,
            @RequestParam(required = false) Periode periode
    ) {
        return ResponseEntity.ok(backofficeService.getVolumetrie(codePays, periode));
    }

    /**
     * Performance par zone géographique sur la période sélectionnée.
     *
     * GET /api/v1/backoffice/dashboard/performance-zones?
     */
    @GetMapping("/dashboard/performance-zones")
    public ResponseEntity<PerformanceZoneDTO> getPerformanceZones(
            @RequestParam(required = false) String codePays,
            @RequestParam(required = false) Periode periode
    ) {
        return ResponseEntity.ok(backofficeService.getPerformanceZones(codePays, periode));
    }
}
