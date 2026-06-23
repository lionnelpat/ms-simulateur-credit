package bank.cbao.ms_simulateur_credit.repository;

import bank.cbao.ms_simulateur_credit.domain.entity.SimSimulation;
import bank.cbao.ms_simulateur_credit.domain.enums.StatutSimulation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SimSimulationRepository
        extends JpaRepository<SimSimulation, Long>, JpaSpecificationExecutor<SimSimulation> {

    // ── Backoffice liste : eager prospect pour éviter N+1 ──────────────────

    @EntityGraph(attributePaths = {"prospect"})
    @Override
    Page<SimSimulation> findAll(Specification<SimSimulation> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"prospect"})
    @Override
    Optional<SimSimulation> findById(Long id);

    // ── Compteurs et agrégats pour getStats() — null = tous pays ────────────

    @Query("SELECT COUNT(s) FROM SimSimulation s WHERE (:codePays IS NULL OR s.codePays = :codePays)")
    long countStats(@Param("codePays") String codePays);

    @Query("SELECT COUNT(s) FROM SimSimulation s WHERE (:codePays IS NULL OR s.codePays = :codePays) AND s.statut = :statut")
    long countStatsByStatut(@Param("codePays") String codePays, @Param("statut") StatutSimulation statut);

    @Query("SELECT COUNT(s) FROM SimSimulation s WHERE (:codePays IS NULL OR s.codePays = :codePays) AND s.alerteEndettement = true")
    long countStatsAlerteEndettement(@Param("codePays") String codePays);

    @Query("SELECT AVG(s.montant) FROM SimSimulation s WHERE (:codePays IS NULL OR s.codePays = :codePays)")
    BigDecimal findMontantMoyenByCodePays(@Param("codePays") String codePays);

    @Query("SELECT AVG(CAST(s.dureeMois AS double)) FROM SimSimulation s WHERE (:codePays IS NULL OR s.codePays = :codePays)")
    Double findDureeMoyenneByCodePays(@Param("codePays") String codePays);

    @Query("SELECT AVG(s.tauxEndettement) FROM SimSimulation s WHERE (:codePays IS NULL OR s.codePays = :codePays) AND s.tauxEndettement IS NOT NULL")
    BigDecimal findTauxEndettementMoyenByCodePays(@Param("codePays") String codePays);

    @Query("SELECT s.produitCode, s.produitNom, COUNT(s) FROM SimSimulation s WHERE (:codePays IS NULL OR s.codePays = :codePays) GROUP BY s.produitCode, s.produitNom ORDER BY COUNT(s) DESC")
    List<Object[]> findRepartitionParProduit(@Param("codePays") String codePays);

    // ── Dashboard — compteurs avec fenêtre temporelle ────────────────────────
    // Passe null pour :codePays afin d'interroger tous les pays

    @Query("SELECT COUNT(s) FROM SimSimulation s WHERE (:codePays IS NULL OR s.codePays = :codePays) AND s.dateSimulation >= :dateDebut")
    long countDashboard(@Param("codePays") String codePays, @Param("dateDebut") LocalDateTime dateDebut);

    @Query("SELECT COUNT(s) FROM SimSimulation s INNER JOIN s.prospect p WHERE (:codePays IS NULL OR s.codePays = :codePays) AND s.dateSimulation >= :dateDebut")
    long countLeadsDashboard(@Param("codePays") String codePays, @Param("dateDebut") LocalDateTime dateDebut);

    @Query("SELECT COALESCE(SUM(s.montant), 0) FROM SimSimulation s WHERE (:codePays IS NULL OR s.codePays = :codePays) AND s.dateSimulation >= :dateDebut")
    BigDecimal sumMontantDashboard(@Param("codePays") String codePays, @Param("dateDebut") LocalDateTime dateDebut);

    @Query("SELECT COALESCE(AVG(s.montant), 0) FROM SimSimulation s WHERE (:codePays IS NULL OR s.codePays = :codePays) AND s.dateSimulation >= :dateDebut")
    BigDecimal avgMontantDashboard(@Param("codePays") String codePays, @Param("dateDebut") LocalDateTime dateDebut);

    // Simulations SOUMISE depuis > 60j et non archivées (> archive cutoff) — à relancer
    @Query("SELECT COUNT(s) FROM SimSimulation s WHERE (:codePays IS NULL OR s.codePays = :codePays) AND s.statut = bank.cbao.ms_simulateur_credit.domain.enums.StatutSimulation.SOUMISE AND s.dateSimulation < :dateExpiration AND s.dateSimulation >= :dateArchive")
    long countSimulationsEnAttente(
            @Param("codePays") String codePays,
            @Param("dateExpiration") LocalDateTime dateExpiration,
            @Param("dateArchive") LocalDateTime dateArchive);

    // ── Volumétrie hebdomadaire : dates brutes — regroupement par semaine en Java ─

    @Query("SELECT s.dateSimulation FROM SimSimulation s WHERE (:codePays IS NULL OR s.codePays = :codePays) AND s.dateSimulation >= :dateDebut ORDER BY s.dateSimulation")
    List<LocalDateTime> findDateSimulationsDashboard(@Param("codePays") String codePays, @Param("dateDebut") LocalDateTime dateDebut);

    @Query("SELECT s.dateSimulation FROM SimSimulation s INNER JOIN s.prospect p WHERE (:codePays IS NULL OR s.codePays = :codePays) AND s.dateSimulation >= :dateDebut ORDER BY s.dateSimulation")
    List<LocalDateTime> findDateLeadsDashboard(@Param("codePays") String codePays, @Param("dateDebut") LocalDateTime dateDebut);

    // ── Performance par zone géographique ────────────────────────────────────

    @Query("SELECT p.zoneCode, p.zoneLibelle, COUNT(s.id), AVG(s.montant) FROM SimSimulation s JOIN s.prospect p WHERE (:codePays IS NULL OR s.codePays = :codePays) AND s.dateSimulation >= :dateDebut GROUP BY p.zoneCode, p.zoneLibelle ORDER BY COUNT(s.id) DESC")
    List<Object[]> findPerformanceParZone(
            @Param("codePays") String codePays,
            @Param("dateDebut") LocalDateTime dateDebut);
}
