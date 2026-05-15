package bank.cbao.ms_simulateur_credit.domain.entity;

import bank.cbao.ms_simulateur_credit.domain.enums.CanalSimulation;
import bank.cbao.ms_simulateur_credit.domain.enums.StatutSimulation;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entité représentant une simulation de crédit soumise par un prospect.
 * <p>
 * Persistée uniquement lors de la soumission du formulaire de contact
 * (endpoint POST /api/v1/simulations/soumettre).
 * Les simulations calculées sans soumission ne sont jamais stockées.
 * </p>
 * <p>
 * Les données produit (produit_nom, methode_calcul, coefficient_taxe) sont
 * dénormalisées intentionnellement pour garantir la reconstitution exacte
 * des conditions présentées au prospect, même si le produit évolue.
 * </p>
 */
@Entity
@Table(
        name = "sim_simulation",
        indexes = {
                @Index(name = "idx_sim_pays_statut",    columnList = "code_pays, statut"),
                @Index(name = "idx_sim_produit",         columnList = "code_pays, produit_code"),
                @Index(name = "idx_sim_date",            columnList = "code_pays, date_simulation"),
                @Index(name = "idx_sim_alerte",          columnList = "code_pays, alerte_endettement")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SimSimulation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ===== ISOLATION MULTI-PAYS =====

    /**
     * Code ISO du pays (SN, BJ, BF, NE).
     * Colonne de partitionnement logique — toutes les requêtes filtrent sur ce champ.
     */
    @Column(name = "code_pays", nullable = false, length = 2)
    private String codePays;

    // ===== DONNÉES PRODUIT DÉNORMALISÉES =====

    @Column(name = "produit_code", nullable = false, length = 50)
    private String produitCode;

    @Column(name = "produit_nom", nullable = false, length = 150)
    private String produitNom;

    @Column(name = "methode_calcul", nullable = false, length = 50)
    private String methodeCalcul;

    // ===== PARAMÈTRES SAISIS PAR LE PROSPECT =====

    /** Capital emprunté en FCFA */
    @Column(name = "montant", nullable = false, precision = 15, scale = 2)
    private BigDecimal montant;

    /** Durée de remboursement en mois */
    @Column(name = "duree_mois", nullable = false)
    private Integer dureeMois;

    /** Taux annuel HT saisi par le prospect (avant majoration) */
    @Column(name = "taux_saisi", nullable = false, precision = 6, scale = 3)
    private BigDecimal tauxSaisi;

    /** Salaire net mensuel en FCFA — optionnel, utilisé pour le taux d'endettement */
    @Column(name = "salaire", precision = 15, scale = 2)
    private BigDecimal salaire;

    // ===== RÉSULTATS CALCULÉS =====

    /**
     * Taux annuel effectif appliqué = taux_saisi + coefficient_taxe.
     * Stocké pour traçabilité et vérification audit.
     */
    @Column(name = "taux_effectif", nullable = false, precision = 6, scale = 3)
    private BigDecimal tauxEffectif;

    /**
     * Coefficient de majoration appliqué au moment de la simulation.
     * Dénormalisé pour reconstitution exacte des conditions.
     */
    @Column(name = "coefficient_taxe", nullable = false, precision = 6, scale = 3)
    private BigDecimal coefficientTaxe;

    /** Mensualité calculée, arrondie à l'entier supérieur à 2 décimales */
    @Column(name = "montant_echeance", nullable = false, precision = 15, scale = 2)
    private BigDecimal montantEcheance;

    /** Montant total remboursé = montant_echeance × duree_mois */
    @Column(name = "montant_total_credit", nullable = false, precision = 15, scale = 2)
    private BigDecimal montantTotalCredit;

    /** Coût total des intérêts = montant_total_credit - montant */
    @Column(name = "montant_total_interets", nullable = false, precision = 15, scale = 2)
    private BigDecimal montantTotalInterets;

    /** Taux d'endettement = (montant_echeance / salaire) × 100. Null si salaire non fourni. */
    @Column(name = "taux_endettement", precision = 5, scale = 2)
    private BigDecimal tauxEndettement;

    /**
     * Indique si une alerte de sur-endettement a été affichée au prospect.
     * Null si salaire non fourni, true si taux_endettement > 33% (seuil BCEAO).
     */
    @Column(name = "alerte_endettement")
    private Boolean alerteEndettement;

    // ===== MÉTADONNÉES =====

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 20)
    @Builder.Default
    private StatutSimulation statut = StatutSimulation.SOUMISE;

    @Enumerated(EnumType.STRING)
    @Column(name = "canal", nullable = false, length = 30)
    @Builder.Default
    private CanalSimulation canal = CanalSimulation.WEB;

    @Column(name = "date_simulation", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime dateSimulation = LocalDateTime.now();

    // ===== RELATION =====

    /**
     * Prospect ayant soumis cette simulation.
     * CascadeType.ALL : la création/suppression du prospect suit celle de la simulation.
     * FetchType.LAZY : le prospect n'est chargé que si explicitement accédé.
     */
    @OneToOne(mappedBy = "simulation", cascade = CascadeType.ALL,
            fetch = FetchType.LAZY, optional = false)
    private SimProspect prospect;
}
