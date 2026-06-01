package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.config.SimulateurProperties.ProduitConfig;
import bank.cbao.ms_simulateur_credit.dto.response.LigneAmortissementDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;
import bank.cbao.ms_simulateur_credit.service.CalculMoteurService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Implémentation du moteur de calcul de simulation de crédit.
 *
 * <p><b>Formule métier validée par CBAO :</b></p>
 * <pre>
 *   t = taux_effectif_annuel / 12 / 100
 *   M = C × t / (1 − (1+t)^(−n))
 * </pre>
 *
 * <p><b>Règles d'arrondi :</b></p>
 * <ul>
 *   <li>Montants (échéance, totaux, amortissement) → arrondi CEILING à l'entier supérieur
 *       (zone FCFA — pas de centimes). Stockés en NUMERIC(15,2) avec décimales à zéro.</li>
 *   <li>Taux → conservés à 3 décimales (HALF_UP)</li>
 *   <li>Taux d'endettement → 2 décimales (HALF_UP)</li>
 * </ul>
 *
 * <p>Aucune I/O dans cette classe — testable de façon totalement isolée.</p>
 */
@Slf4j
@Service
public class CalculMoteurServiceImpl implements CalculMoteurService {

    /** Précision pour les calculs intermédiaires */
    private static final MathContext MC = MathContext.DECIMAL64;

    /**
     * Arrondi FCFA : entier supérieur, puis stocké avec 2 décimales à zéro.
     * Exemple : 91245.13 → 91246 → 91246.00
     */
    private static final int SCALE_FCFA = 0;

    /** Échelle de stockage DB — NUMERIC(15,2) */
    private static final int SCALE_DB = 0;

    /** Échelle pour les taux — 3 décimales */
    private static final int SCALE_TAUX = 3;

    /** Échelle pour le taux d'endettement — 2 décimales */
    private static final int SCALE_ENDETTEMENT = 2;

    /** 100 en BigDecimal */
    private static final BigDecimal CENT = new BigDecimal("100");

    @Override
    public SimulationResultDTO calculerEcheance(
            BigDecimal capital,
            int dureeMois,
            BigDecimal tauxSaisi,
            BigDecimal salaire,
            ProduitConfig config) {

        // ── 1. Taux effectif = taux saisi HT + coefficient de majoration ──
        BigDecimal tauxEffectifAnnuel = tauxSaisi
                .add(config.getCoefficientTaxe())
                .setScale(SCALE_TAUX, RoundingMode.HALF_UP);

        // ── 2. Taux mensuel = taux_effectif_annuel / 12 / 100 ──
        BigDecimal tauxMensuel = tauxEffectifAnnuel
                .divide(BigDecimal.valueOf(12), MC)
                .divide(CENT, MC);

        log.debug("Calcul simulation mensualité — capital={} FCFA, durée={} mois, "
                        + "taux_saisi={}%, taux_effectif={}%, taux_mensuel={}",
                capital, dureeMois, tauxSaisi, tauxEffectifAnnuel, tauxMensuel);

        // ── 3. Mensualité : M = C × t / (1 − (1+t)^(−n)) ──
        // Arrondie à l'entier supérieur — zone FCFA
        BigDecimal echeance = calculerMensualite(capital, tauxMensuel, dureeMois);

        // ── 4. Totaux (arrondis à l'entier supérieur) ──
        BigDecimal montantTotalCredit = arrondirFCFA(
                echeance.multiply(BigDecimal.valueOf(dureeMois), MC));

        BigDecimal montantTotalInterets = arrondirFCFA(
                montantTotalCredit.subtract(capital));

        // ── 5. Taux d'endettement (optionnel — uniquement si salaire fourni) ──
        BigDecimal tauxEndettement = null;
        Boolean alerteEndettement = null;

        if (salaire != null) {
            tauxEndettement = echeance
                    .divide(salaire, MC)
                    .multiply(CENT)
                    .setScale(SCALE_ENDETTEMENT, RoundingMode.HALF_UP);

            alerteEndettement = tauxEndettement.compareTo(config.getTauxEndettementMax()) > 0;

            if (Boolean.TRUE.equals(alerteEndettement)) {
                log.warn("Alerte endettement : taux={}% > seuil={}%",
                        tauxEndettement, config.getTauxEndettementMax());
            }
        }

        // ── 6. Tableau d'amortissement ──
        List<LigneAmortissementDTO> tableau =
                genererTableauAmortissement(capital, tauxMensuel, echeance, dureeMois);

        return SimulationResultDTO.builder()
                .montantEcheance(echeance)
                .montantTotalCredit(montantTotalCredit)
                .montantTotalInterets(montantTotalInterets)
                .tauxEndettement(tauxEndettement)
                .alerteEndettement(alerteEndettement)
                .tableauAmortissement(tableau)
                .build();
    }


    @Override
    public SimulationResultDTO calculerCapaciteEmprunt(
            BigDecimal mensualite,
            int dureeMois,
            BigDecimal tauxSaisi,
            BigDecimal salaire,
            ProduitConfig config) {


        // ── 1. Taux effectif = taux saisi HT + coefficient de majoration ──
        BigDecimal tauxEffectifAnnuel = tauxSaisi
                .add(config.getCoefficientTaxe())
                .setScale(SCALE_TAUX, RoundingMode.HALF_UP);

        // ── 2. Taux mensuel = taux_effectif_annuel / 12 / 100 ──
        BigDecimal tauxMensuel = tauxEffectifAnnuel
                .divide(BigDecimal.valueOf(12), MC)
                .divide(CENT, MC);

        log.debug("Calcul simulation capacité emprunt — mensualite={} FCFA, durée={} mois, "
                        + "taux_saisi={}%, taux_effectif={}%, taux_mensuel={}",
                mensualite, dureeMois, tauxSaisi, tauxEffectifAnnuel, tauxMensuel);

        // ── 3. Capacité d'emprunt : C = M × (1 − (1+t)^(−n)) / t ──

        // Arrondie à l'entier supérieur — zone FCFA
        BigDecimal montantEmprunt = calculerMontantEmprunt(mensualite, tauxMensuel, dureeMois);

        // ── 4. Totaux (arrondis à l'entier supérieur) ──
        BigDecimal montantTotalCredit = arrondirFCFA(
                mensualite.multiply(BigDecimal.valueOf(dureeMois), MC));

        BigDecimal montantTotalInterets = arrondirFCFA(
                montantTotalCredit.subtract(montantEmprunt));

        // ── 5. Taux d'endettement (optionnel — uniquement si salaire fourni) ──
        BigDecimal tauxEndettement = null;
        Boolean alerteEndettement = null;

        if (salaire != null) {
            tauxEndettement = mensualite
                    .divide(salaire, MC)
                    .multiply(CENT)
                    .setScale(SCALE_ENDETTEMENT, RoundingMode.HALF_UP);

            alerteEndettement = tauxEndettement.compareTo(config.getTauxEndettementMax()) > 0;

            if (Boolean.TRUE.equals(alerteEndettement)) {
                log.warn("Alerte endettement : taux={}% > seuil={}%",
                        tauxEndettement, config.getTauxEndettementMax());
            }
        }

        // ── 6. Tableau d'amortissement ──
        List<LigneAmortissementDTO> tableau =
                genererTableauAmortissement(montantEmprunt, tauxMensuel, mensualite, dureeMois);

        return SimulationResultDTO.builder()
                .montantEcheance(mensualite)
                .montantTotalCredit(montantTotalCredit)
                .montantTotalInterets(montantTotalInterets)
                .tauxEndettement(tauxEndettement)
                .alerteEndettement(alerteEndettement)
                .tableauAmortissement(tableau)
                .build();



    }

    // =========================================================
    // Méthodes privées
    // =========================================================

    /**
     * Applique la formule métier : M = C × t / (1 − (1+t)^(−n))
     * <p>
     * Arrondi CEILING à l'entier supérieur (zone FCFA),
     * puis setScale(2) pour la compatibilité NUMERIC(15,2) en base.
     * </p>
     * Exemple : 91245.13 → 91246.00
     */
    private BigDecimal calculerMensualite(BigDecimal capital, BigDecimal tauxMensuel, int n) {
        // (1 + t)
        BigDecimal unPlusT = BigDecimal.ONE.add(tauxMensuel, MC);

        // (1 + t)^n
        BigDecimal unPlusTpowN = unPlusT.pow(n, MC);

        // (1 + t)^(-n) = 1 / (1 + t)^n
        BigDecimal unPlusTpowMinusN = BigDecimal.ONE.divide(unPlusTpowN, MC);

        // 1 - (1 + t)^(-n)
        BigDecimal denominateur = BigDecimal.ONE.subtract(unPlusTpowMinusN, MC);

        // M = C × t / denominateur
        BigDecimal mensualite = capital
                .multiply(tauxMensuel, MC)
                .divide(denominateur, MC);

        return arrondirFCFA(mensualite);
    }


    /**
     * Calcule la capacité d'emprunt maximale à partir d'une mensualité donnée.
     *
     * <p>Formule inverse de la mensualité :</p>
     * <pre>
     *   C = M × (1 − (1+t)^(−n)) / t
     * </pre>
     *
     * @param mensualiteMax mensualité maximale que le prospect peut supporter
     * @param tauxMensuel   taux mensuel effectif (taux_annuel / 12 / 100)
     * @param n             durée en mois
     * @return capital empruntable maximum, arrondi à l'entier inférieur (FLOOR)
     */
    private BigDecimal calculerMontantEmprunt(
            BigDecimal mensualiteMax,
            BigDecimal tauxMensuel,
            int n) {

        // (1 + t)
        BigDecimal unPlusT = BigDecimal.ONE.add(tauxMensuel, MC);

        // (1 + t)^n
        BigDecimal unPlusTpowN = unPlusT.pow(n, MC);

        // (1 + t)^(-n) = 1 / (1 + t)^n
        BigDecimal unPlusTpowMinusN = BigDecimal.ONE.divide(unPlusTpowN, MC);

        // 1 - (1 + t)^(-n)
        BigDecimal facteur = BigDecimal.ONE.subtract(unPlusTpowMinusN, MC);

        // C = M × facteur / t
        BigDecimal capital = mensualiteMax
                .multiply(facteur, MC)
                .divide(tauxMensuel, MC);

        // FLOOR — on n'emprunte jamais plus que ce qu'on peut rembourser
        return capital.setScale(0, RoundingMode.FLOOR).setScale(SCALE_DB);
    }


    /**
     * Arrondi FCFA : entier supérieur (CEILING), stocké avec 2 décimales.
     * Centralise la règle métier d'arrondi pour tous les montants.
     */
    private BigDecimal arrondirFCFA(BigDecimal valeur) {
        return valeur
                .setScale(SCALE_FCFA, RoundingMode.CEILING)  // → entier supérieur
                .setScale(SCALE_DB);                           // → xx.00 pour DB
    }

    /**
     * Génère le tableau d'amortissement ligne par ligne.
     * <p>
     * Tous les montants sont arrondis à l'entier supérieur (zone FCFA).
     * La dernière ligne ajuste l'amortissement pour clôturer le capital exactement à 0.
     * </p>
     */
    private List<LigneAmortissementDTO> genererTableauAmortissement(
            BigDecimal capital,
            BigDecimal tauxMensuel,
            BigDecimal echeance,
            int dureeMois) {

        List<LigneAmortissementDTO> tableau = new ArrayList<>(dureeMois);
        BigDecimal capitalRestant = capital;

        for (int i = 1; i <= dureeMois; i++) {
            BigDecimal capitalDebut = capitalRestant;

            // Intérêts de la période — arrondi HALF_UP (pas CEILING sur les intérêts intermédiaires)
            BigDecimal interets = capitalDebut
                    .multiply(tauxMensuel, MC)
                    .setScale(SCALE_DB, RoundingMode.HALF_UP);

            // Amortissement = échéance - intérêts
            BigDecimal amortissement = echeance.subtract(interets);

            // Dernière ligne : clôture exacte du capital restant
            if (i == dureeMois) {
                amortissement = capitalRestant;
            }

            // Capital fin
            BigDecimal capitalFin = capitalRestant
                    .subtract(amortissement)
                    .setScale(SCALE_DB, RoundingMode.HALF_UP);

            // Garde-fou : éviter capital négatif sur la dernière ligne
            if (capitalFin.compareTo(BigDecimal.ZERO) < 0) {
                capitalFin = BigDecimal.ZERO;
            }

            tableau.add(LigneAmortissementDTO.builder()
                    .ligne(i)
                    .capitalDebut(capitalDebut.setScale(SCALE_DB, RoundingMode.HALF_UP))
                    .interets(interets)
                    .amortissement(amortissement.setScale(SCALE_DB, RoundingMode.HALF_UP))
                    .capitalFin(capitalFin)
                    .echeance(echeance)
                    .build());

            capitalRestant = capitalFin;
        }

        return tableau;
    }
}
