package bank.cbao.ms_simulateur_credit.repository;

import bank.cbao.ms_simulateur_credit.domain.entity.SimProspect;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository JPA pour les prospects.
 * Un même email ou téléphone peut apparaître plusieurs fois (comportement intentionnel).
 */
@Repository
public interface SimProspectRepository extends JpaRepository<SimProspect, Long> {

    /**
     * Recherche les soumissions d'un prospect par email.
     * Utile pour le back-office pour regrouper les demandes d'un même prospect.
     */
    List<SimProspect> findByEmailIgnoreCase(String email);

    /**
     * Recherche les soumissions d'un prospect par téléphone.
     */
    List<SimProspect> findByTelephone(String telephone);
}
