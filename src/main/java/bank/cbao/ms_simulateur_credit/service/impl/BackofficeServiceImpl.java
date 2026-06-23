package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.domain.entity.SimProspect;
import bank.cbao.ms_simulateur_credit.domain.entity.SimSimulation;
import bank.cbao.ms_simulateur_credit.domain.enums.Periode;
import bank.cbao.ms_simulateur_credit.domain.enums.StatutSimulation;
import bank.cbao.ms_simulateur_credit.dto.request.FiltreSimulationDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.DashboardStatsDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.PerformanceZoneDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.SimulationDetailDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.SimulationListItemDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.StatsSimulationDTO;
import bank.cbao.ms_simulateur_credit.dto.response.backoffice.VolumetrieHebdomadaireDTO;
import bank.cbao.ms_simulateur_credit.repository.SimSimulationRepository;
import bank.cbao.ms_simulateur_credit.service.BackofficeService;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BackofficeServiceImpl implements BackofficeService {

    private static final int ARCHIVE_JOURS = 90;
    private static final int EXPIRATION_JOURS = 60;

    private final SimSimulationRepository repository;

    // =========================================================
    // Liste simulations
    // =========================================================

    @Override
    public Page<SimulationListItemDTO> rechercherSimulations(FiltreSimulationDTO filtre, Pageable pageable) {
        log.debug("Recherche simulations — filtre={}", filtre);
        return repository.findAll(buildSpecification(filtre, false), pageable)
                .map(this::toListItem);
    }

    @Override
    public Page<SimulationListItemDTO> listerLeads(FiltreSimulationDTO filtre, Pageable pageable) {
        log.debug("Liste leads — filtre={}", filtre);
        return repository.findAll(buildSpecification(filtre, true), pageable)
                .map(this::toListItem);
    }

    // =========================================================
    // Détail
    // =========================================================

    @Override
    public SimulationDetailDTO getSimulationDetail(Long id, String codePays) {
        SimSimulation simulation = repository.findById(id)
                .filter(s -> codePays == null || s.getCodePays().equalsIgnoreCase(codePays))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Simulation introuvable — id=" + id));
        return toDetail(simulation);
    }

    // =========================================================
    // Stats agrégées (existant)
    // =========================================================

    @Override
    public StatsSimulationDTO getStats(String codePays) {
        String pays = normaliserPays(codePays);
        log.debug("Calcul stats simulations — pays={}", pays != null ? pays : "ALL");

        long total    = repository.countStats(pays);
        long soumises = repository.countStatsByStatut(pays, StatutSimulation.SOUMISE);
        long enCours  = repository.countStatsByStatut(pays, StatutSimulation.EN_COURS);
        long traitees = repository.countStatsByStatut(pays, StatutSimulation.TRAITEE);
        long annulees = repository.countStatsByStatut(pays, StatutSimulation.ANNULEE);
        long alertes  = repository.countStatsAlerteEndettement(pays);

        BigDecimal montantMoyen = nullSafe(repository.findMontantMoyenByCodePays(pays));

        Double dureeMoyenneRaw = repository.findDureeMoyenneByCodePays(pays);
        BigDecimal dureeMoyenne = dureeMoyenneRaw != null
                ? BigDecimal.valueOf(dureeMoyenneRaw).setScale(1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal tauxEndettementMoyen = nullSafe(repository.findTauxEndettementMoyenByCodePays(pays));

        List<StatsSimulationDTO.StatProduitDTO> repartition = repository
                .findRepartitionParProduit(pays)
                .stream()
                .map(row -> new StatsSimulationDTO.StatProduitDTO(
                        (String) row[0],
                        (String) row[1],
                        (Long)   row[2]))
                .toList();

        return new StatsSimulationDTO(
                pays, total, soumises, enCours, traitees, annulees, alertes,
                montantMoyen, dureeMoyenne, tauxEndettementMoyen, repartition);
    }

    // =========================================================
    // Dashboard KPIs
    // =========================================================

    @Override
    public DashboardStatsDTO getDashboardStats(String codePays, Periode periode) {
        Periode p = periode != null ? periode : Periode.TRENTE_JOURS;
        LocalDateTime dateDebut = p.dateDebut();
        LocalDateTime archiveCutoff = archiveCutoff();

        String pays = normaliserPays(codePays);

        long totalSims  = repository.countDashboard(pays, dateDebut);
        long totalLeads = repository.countLeadsDashboard(pays, dateDebut);

        double tauxConversion = totalSims > 0
                ? round2((double) totalLeads / totalSims * 100)
                : 0.0;

        BigDecimal montantCumule = repository.sumMontantDashboard(pays, dateDebut);
        BigDecimal montantMoyen  = repository.avgMontantDashboard(pays, dateDebut);

        long simulationsEnAttente = repository.countSimulationsEnAttente(
                pays,
                LocalDateTime.now().minusDays(EXPIRATION_JOURS),
                archiveCutoff);

        // Évolution vs période précédente de même durée
        long dureePeriode = java.time.Duration.between(dateDebut, LocalDateTime.now()).toDays();
        LocalDateTime periodePrec = dateDebut.minusDays(dureePeriode);
        long simsPrec = repository.countDashboard(pays, periodePrec) - totalSims;
        Double evolutionPct = simsPrec > 0
                ? round2((double)(totalSims - simsPrec) / simsPrec * 100)
                : null;

        return new DashboardStatsDTO(
                codePays,
                p.name(),
                totalSims,
                totalLeads,
                tauxConversion,
                nullSafe(montantCumule),
                nullSafe(montantMoyen),
                simulationsEnAttente,
                evolutionPct);
    }

    // =========================================================
    // Volumétrie hebdomadaire (8 semaines glissantes)
    // =========================================================

    @Override
    public VolumetrieHebdomadaireDTO getVolumetrie(String codePays, Periode periode) {
        Periode p = periode != null ? periode : Periode.TRENTE_JOURS;
        LocalDateTime dateDebut = Periode.TOUT.dateDebut(); // toujours 8 semaines max = 56j ≤ 90j archive

        String pays = normaliserPays(codePays);

        List<LocalDateTime> datesSims  = repository.findDateSimulationsDashboard(pays, dateDebut);
        List<LocalDateTime> datesLeads = repository.findDateLeadsDashboard(pays, dateDebut);

        Map<String, Long> simsParSemaine  = grouperParSemaine(datesSims);
        Map<String, Long> leadsParSemaine = grouperParSemaine(datesLeads);

        // Construire les 8 dernières semaines dans l'ordre chronologique
        List<VolumetrieHebdomadaireDTO.SemaineDTO> semaines = new ArrayList<>();
        LocalDateTime curseur = LocalDateTime.now();
        for (int i = 7; i >= 0; i--) {
            LocalDateTime semaine = curseur.minusWeeks(i);
            int annee = semaine.get(IsoFields.WEEK_BASED_YEAR);
            int numSemaine = semaine.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
            String label = "S" + numSemaine;
            String key = annee + "-" + numSemaine;

            semaines.add(new VolumetrieHebdomadaireDTO.SemaineDTO(
                    label,
                    simsParSemaine.getOrDefault(key, 0L),
                    leadsParSemaine.getOrDefault(key, 0L)
            ));
        }

        return new VolumetrieHebdomadaireDTO(semaines);
    }

    // =========================================================
    // Performance par zone
    // =========================================================

    @Override
    public PerformanceZoneDTO getPerformanceZones(String codePays, Periode periode) {
        Periode p = periode != null ? periode : Periode.TRENTE_JOURS;
        String pays = normaliserPays(codePays);

        List<Object[]> rows = repository.findPerformanceParZone(pays, p.dateDebut());

        long totalLeads = rows.stream().mapToLong(r -> (Long) r[2]).sum();

        List<PerformanceZoneDTO.ZoneDTO> zones = rows.stream().map(row -> {
            String zoneCode     = (String)     row[0];
            String zoneLibelle  = (String)     row[1];
            long   leadsZone    = (Long)        row[2];
            BigDecimal montMoyen = row[3] != null
                    ? BigDecimal.valueOf(((Number) row[3]).doubleValue()).setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            double tauxConv = totalLeads > 0
                    ? round2((double) leadsZone / totalLeads * 100)
                    : 0.0;
            return new PerformanceZoneDTO.ZoneDTO(zoneCode, zoneLibelle, leadsZone, montMoyen, tauxConv);
        }).toList();

        return new PerformanceZoneDTO(zones);
    }

    // =========================================================
    // Specification dynamique
    // =========================================================

    private Specification<SimSimulation> buildSpecification(FiltreSimulationDTO f, boolean leadsOnly) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // Archive — toujours exclure les >90j
            predicates.add(cb.greaterThanOrEqualTo(root.get("dateSimulation"), archiveCutoff()));

            // codePays optionnel
            if (hasValue(f.codePays())) {
                predicates.add(cb.equal(cb.upper(root.get("codePays")), f.codePays().toUpperCase()));
            }

            // Période prédéfinie (priorité sur dateDebut/dateFin si fournie)
            if (f.periode() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("dateSimulation"), f.periode().dateDebut()));
            } else {
                if (f.dateDebut() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(
                            root.get("dateSimulation"), f.dateDebut().atStartOfDay()));
                }
                if (f.dateFin() != null) {
                    predicates.add(cb.lessThan(
                            root.get("dateSimulation"), f.dateFin().plusDays(1).atStartOfDay()));
                }
            }

            if (f.produitCode() != null && !f.produitCode().isBlank()) {
                predicates.add(cb.equal(root.get("produitCode"), f.produitCode()));
            }

            if (f.statut() != null) {
                predicates.add(cb.equal(root.get("statut"), f.statut()));
            }

            if (f.alerteEndettement() != null) {
                predicates.add(cb.equal(root.get("alerteEndettement"), f.alerteEndettement()));
            }

            // Gestion du JOIN prospect (INNER si leads seulement, LEFT si search)
            Join<SimSimulation, SimProspect> prospectJoin = null;

            if (leadsOnly || Boolean.TRUE.equals(f.estLead())) {
                prospectJoin = root.join("prospect", JoinType.INNER);
            }

            if (hasValue(f.search())) {
                if (prospectJoin == null) {
                    prospectJoin = root.join("prospect", JoinType.LEFT);
                }
                String pattern = "%" + f.search().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(prospectJoin.get("email")),     pattern),
                        cb.like(cb.lower(prospectJoin.get("nom")),       pattern),
                        cb.like(cb.lower(prospectJoin.get("prenom")),    pattern),
                        cb.like(cb.lower(prospectJoin.get("telephone")), pattern)
                ));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    // =========================================================
    // Mapping entité → DTO
    // =========================================================

    private SimulationListItemDTO toListItem(SimSimulation s) {
        SimProspect p = s.getProspect();
        return new SimulationListItemDTO(
                s.getId(),
                s.getCodePays(),
                s.getProduitCode(),
                s.getProduitNom(),
                s.getMontant(),
                s.getDureeMois(),
                s.getMontantEcheance(),
                s.getTauxSaisi(),
                s.getTauxEffectif(),
                s.getTauxEndettement(),
                s.getAlerteEndettement(),
                s.getStatut(),
                s.getCanal() != null ? s.getCanal().name() : null,
                s.getDateSimulation(),
                p != null ? p.getNom()        : null,
                p != null ? p.getPrenom()     : null,
                p != null ? p.getEmail()      : null,
                p != null ? p.getTelephone()  : null,
                p != null ? p.getZoneCode()   : null,
                p != null ? p.getZoneLibelle(): null
        );
    }

    private SimulationDetailDTO toDetail(SimSimulation s) {
        SimProspect p = s.getProspect();
        SimulationDetailDTO.ProspectDetailDTO prospectDTO = p == null ? null :
                new SimulationDetailDTO.ProspectDetailDTO(
                        p.getId(), p.getNom(), p.getPrenom(), p.getEmail(),
                        p.getTelephone(), p.getZoneCode(), p.getZoneLibelle(), p.getDateContact());

        return new SimulationDetailDTO(
                s.getId(),
                s.getCodePays(),
                s.getProduitCode(),
                s.getProduitNom(),
                s.getMethodeCalcul(),
                s.getMontant(),
                s.getDureeMois(),
                s.getTauxSaisi(),
                s.getCoefficientTaxe(),
                s.getTauxEffectif(),
                s.getMontantEcheance(),
                s.getMontantTotalCredit(),
                s.getMontantTotalInterets(),
                s.getSalaire(),
                s.getTauxEndettement(),
                s.getAlerteEndettement(),
                s.getStatut(),
                s.getCanal(),
                s.getDateSimulation(),
                prospectDTO
        );
    }

    // =========================================================
    // Utilitaires
    // =========================================================

    private LocalDateTime archiveCutoff() {
        return LocalDateTime.now().minusDays(ARCHIVE_JOURS);
    }

    private String normaliserPays(String codePays) {
        return (codePays != null && !codePays.isBlank()) ? codePays.toUpperCase() : null;
    }

    private boolean hasValue(String s) {
        return s != null && !s.isBlank();
    }

    private BigDecimal nullSafe(BigDecimal value) {
        return value != null ? value.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private Map<String, Long> grouperParSemaine(List<LocalDateTime> dates) {
        return dates.stream().collect(Collectors.groupingBy(
                d -> d.get(IsoFields.WEEK_BASED_YEAR) + "-" + d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR),
                Collectors.counting()
        ));
    }
}
