package bank.cbao.ms_simulateur_credit.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Entité représentant le prospect ayant soumis une simulation de crédit.
 * <p>
 * Toujours liée à une {@link SimSimulation} — un prospect sans simulation
 * est impossible (contrainte FK NOT NULL).
 * </p>
 * <p>
 * Un même email ou téléphone peut apparaître plusieurs fois dans cette table :
 * chaque simulation est traitée indépendamment (comportement intentionnel).
 * </p>
 * <p>
 * zone_libelle est dénormalisé pour stabilité historique : si la zone est
 * renommée dans le back-office, l'affichage des anciennes simulations reste cohérent.
 * </p>
 */
@Entity
@Table(
        name = "sim_prospect",
        indexes = {
                @Index(name = "idx_prospect_email", columnList = "email"),
                @Index(name = "idx_prospect_tel",   columnList = "telephone"),
                @Index(name = "idx_prospect_zone",  columnList = "zone_code"),
                @Index(name = "idx_prospect_sim",   columnList = "simulation_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SimProspect {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Simulation associée à ce prospect.
     * Relation 1-1 : un prospect est toujours lié à une simulation précise.
     */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "simulation_id", nullable = false, unique = true)
    private SimSimulation simulation;

    @Column(name = "nom", nullable = false, length = 100)
    private String nom;

    @Column(name = "prenom", nullable = false, length = 100)
    private String prenom;

    /** Format international (ex: +221771234567) */
    @Column(name = "telephone", nullable = false, length = 20)
    private String telephone;

    @Column(name = "email", nullable = false, length = 150)
    private String email;

    /** Code de la zone (ex: SN_DAKAR_PLATEAU) — valeur opaque en itération 1 */
    @Column(name = "zone_code", nullable = false, length = 50)
    private String zoneCode;

    /** Libellé dénormalisé pour stabilité historique */
    @Column(name = "zone_libelle", length = 150)
    private String zoneLibelle;

    @Column(name = "date_contact", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime dateContact = LocalDateTime.now();
}
