package bank.cbao.ms_simulateur_credit.repository;

import bank.cbao.ms_simulateur_credit.domain.entity.SimSimulation;
import bank.cbao.ms_simulateur_credit.domain.enums.StatutSimulation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository JPA pour les simulations.
 * Les requêtes de consultation back-office filtrent toujours sur code_pays
 * pour garantir l'isolation multi-pays.
 */
@Repository
public interface SimSimulationRepository extends JpaRepository<SimSimulation, Long> {

    /**
     * Liste paginée des simulations par pays — vue principale back-office.
     */
    Page<SimSimulation> findByCodePaysOrderByDateSimulationDesc(
            String codePays, Pageable pageable);

    /**
     * Liste paginée des simulations par pays et statut.
     */
    Page<SimSimulation> findByCodePaysAndStatutOrderByDateSimulationDesc(
            String codePays, StatutSimulation statut, Pageable pageable);

    /**
     * Liste paginée des simulations par pays et produit.
     */
    Page<SimSimulation> findByCodePaysAndProduitCodeOrderByDateSimulationDesc(
            String codePays, String produitCode, Pageable pageable);

    /**
     * Nombre de simulations avec alerte d'endettement par pays.
     * Utile pour les tableaux de bord back-office.
     */
    long countByCodePaysAndAlerteEndettementTrue(String codePays);
}
